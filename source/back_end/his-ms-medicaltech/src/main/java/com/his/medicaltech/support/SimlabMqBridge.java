package com.his.medicaltech.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.his.medicaltech.config.SimlabProperties;
import com.his.medicaltech.dto.SimInspectionResultDTO;
import com.his.medicaltech.service.MedicalTechService;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HIS ↔ 仿真平台的 MQ 通道（EMQX）。
 *
 * <p>为什么走 MQ 而不是直连 HTTP：检查单从缴费到出结果是分钟级的异步链路，
 * 用 HTTP 直推意味着 HIS 得等仿真平台在线、还得处理超时重试与签名；换成 MQ 后
 * 两边只依赖 broker：HIS 缴费/签到发一条任务消息，仿真平台排完队把结果发回来，
 * 谁重启都不影响对方，也不会把仿真链路的抖动传回收费/签到主流程。
 *
 * <p>消息口径（两边一致）：
 * <pre>
 * 任务   topic = his/sim/exam/task
 *        {"msgId","event":"ASSIGNED|ARRIVED","ts":epochMillis,"data":{检查单快照}}
 * 结果   topic = his/sim/exam/result
 *        {"msgId","ts":epochMillis,"data":{recordId,resultDescription,resultConclusion,
 *                                          suggestions,positiveFlag,source}}
 * </pre>
 *
 * <p>订阅侧做 msgId 去重（QoS1 可能重复投递），落库仍走
 * {@link MedicalTechService#applySimInspectionResult}，与原来的 HTTP 回调同一套业务逻辑，
 * 只是传输层换了，报告照样进「待审核」。
 */
@Slf4j
@Component
// 结果主题要启动即订阅，懒初始化会漏掉仿真平台早到的回传
@Lazy(false)
public class SimlabMqBridge {

    /** 去重窗口按条数封顶，避免长跑内存无限涨。 */
    private static final int DEDUPE_CAPACITY = 4096;

    private final SimlabProperties props;
    private final ObjectProvider<MedicalTechService> serviceProvider;
    private final ObjectMapper objectMapper;

    private final Map<String, Long> seenMsgIds = new ConcurrentHashMap<>();
    private final AtomicBoolean connecting = new AtomicBoolean(false);
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "simlab-mq-worker");
        t.setDaemon(true);
        return t;
    });

    private MqttAsyncClient client;
    private volatile boolean closing;

    public SimlabMqBridge(SimlabProperties props,
                          ObjectProvider<MedicalTechService> serviceProvider,
                          ObjectMapper objectMapper) {
        this.props = props;
        this.serviceProvider = serviceProvider;
        this.objectMapper = objectMapper;
    }

    private boolean mqEnabled() {
        return props.isEnabled() && "mq".equalsIgnoreCase(props.getTransport());
    }

    @PostConstruct
    public void init() {
        if (!mqEnabled()) {
            log.info("[simlab-mq] 未启用（transport={}），检查任务仍走 HTTP 直推", props.getTransport());
            return;
        }
        worker.execute(this::connectLoop);
        log.info("[simlab-mq] 启用：broker={} 任务主题={} 结果主题={}",
                props.getMqBroker(), props.getMqTaskTopic(), props.getMqResultTopic());
    }

    private void connectLoop() {
        int attempt = 0;
        while (!closing) {
            try {
                ensureClient();
                MqttConnectOptions opts = new MqttConnectOptions();
                opts.setCleanSession(true);
                opts.setAutomaticReconnect(false);
                opts.setConnectionTimeout(10);
                opts.setKeepAliveInterval(30);
                opts.setMaxInflight(50);
                client.connect(opts).waitForCompletion(10_000);
                client.subscribe(props.getMqResultTopic(), props.getMqQos()).waitForCompletion(5_000);
                log.info("[simlab-mq] 已连接 {}，订阅结果主题 {}", props.getMqBroker(), props.getMqResultTopic());
                return;
            } catch (Exception e) {
                attempt++;
                long delay = Math.min(30, attempt * 2L);
                log.warn("[simlab-mq] 连接失败（第 {} 次）：{}，{} 秒后重试", attempt, e.getMessage(), delay);
                sleep(delay);
            }
        }
    }

    private void ensureClient() throws MqttException {
        if (client != null) {
            return;
        }
        synchronized (this) {
            if (client != null) {
                return;
            }
            client = new MqttAsyncClient(props.getMqBroker(),
                    props.getMqClientId() + "-" + System.currentTimeMillis() % 10000,
                    new MemoryPersistence());
            client.setCallback(new MqttCallbackExtended() {
                @Override
                public void connectComplete(boolean reconnect, String serverURI) {
                    if (reconnect) {
                        try {
                            client.subscribe(props.getMqResultTopic(), props.getMqQos()).waitForCompletion(5_000);
                            log.info("[simlab-mq] 重连成功，重新订阅 {}", props.getMqResultTopic());
                        } catch (Exception e) {
                            log.warn("[simlab-mq] 重连后订阅失败：{}", e.getMessage());
                        }
                    }
                }

                @Override
                public void connectionLost(Throwable cause) {
                    log.warn("[simlab-mq] 连接断开：{}", cause == null ? "unknown" : cause.getMessage());
                    if (!closing) {
                        worker.execute(SimlabMqBridge.this::reconnect);
                    }
                }

                @Override
                public void messageArrived(String topic, MqttMessage message) {
                    // 只做解析与去重，落库丢给工作线程：MQTT 回调线程被慢 SQL 堵住会拖累整条订阅
                    String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
                    worker.execute(() -> handleResult(payload));
                }

                @Override
                public void deliveryComplete(IMqttDeliveryToken token) {
                }
            });
        }
    }

    private void reconnect() {
        int attempt = 0;
        while (!closing) {
            try {
                if (client != null && client.isConnected()) {
                    return;
                }
                ensureClient();
                MqttConnectOptions opts = new MqttConnectOptions();
                opts.setCleanSession(true);
                opts.setAutomaticReconnect(false);
                opts.setConnectionTimeout(10);
                client.connect(opts).waitForCompletion(10_000);
                client.subscribe(props.getMqResultTopic(), props.getMqQos()).waitForCompletion(5_000);
                log.info("[simlab-mq] 重连成功");
                return;
            } catch (Exception e) {
                attempt++;
                long delay = Math.min(30, attempt * 3L);
                log.warn("[simlab-mq] 重连失败（第 {} 次）：{}", attempt, e.getMessage());
                sleep(delay);
            }
        }
    }

    /**
     * 下发检查任务（缴费建单 ASSIGNED / 签到到检 ARRIVED）。
     *
     * @return true 已投递到 broker；false 未连上（调用方只记日志，不阻断收费/签到）
     */
    public boolean publishTask(String event, ObjectNode data) {
        if (!mqEnabled()) {
            return false;
        }
        try {
            ensureClient();
            if (!client.isConnected()) {
                log.warn("[simlab-mq] broker 未连接，任务未下发 event={} recordNo={}", event, data.path("recordNo").asText());
                return false;
            }
            ObjectNode envelope = envelope(event, data);
            MqttMessage msg = new MqttMessage(objectMapper.writeValueAsBytes(envelope));
            msg.setQos(props.getMqQos());
            client.publish(props.getMqTaskTopic(), msg);
            log.info("[simlab-mq] 已下发 {} recordNo={}", event, data.path("recordNo").asText());
            return true;
        } catch (Exception e) {
            log.warn("[simlab-mq] 任务下发异常 event={}：{}", event, e.getMessage());
            return false;
        }
    }

    private ObjectNode envelope(String event, ObjectNode data) {
        ObjectNode env = objectMapper.createObjectNode();
        env.put("msgId", java.util.UUID.randomUUID().toString());
        env.put("event", event);
        env.put("ts", System.currentTimeMillis());
        env.set("data", data);
        return env;
    }

    private void handleResult(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            String msgId = root.path("msgId").asText("");
            if (!msgId.isBlank() && !markOnce(msgId)) {
                log.info("[simlab-mq] 结果消息重复投递，跳过 msgId={}", msgId);
                return;
            }
            JsonNode data = root.has("data") && root.get("data").isObject() ? root.get("data") : root;
            SimInspectionResultDTO dto = objectMapper.treeToValue(data, SimInspectionResultDTO.class);
            if (dto.getRecordId() == null) {
                log.warn("[simlab-mq] 结果消息缺少 recordId，丢弃：{}", abbreviate(payload));
                return;
            }
            serviceProvider.getObject().applySimInspectionResult(dto);
            log.info("[simlab-mq] 检查结果已落库：recordId={} 阳性={} 来源={}",
                    dto.getRecordId(), dto.getPositiveFlag(), dto.getSource());
        } catch (Exception e) {
            log.warn("[simlab-mq] 结果消息处理失败：{} payload={}", e.getMessage(), abbreviate(payload));
        }
    }

    /** 返回 true 表示首次见到这条消息。 */
    private boolean markOnce(String msgId) {
        if (seenMsgIds.size() > DEDUPE_CAPACITY) {
            seenMsgIds.clear();
        }
        return seenMsgIds.putIfAbsent(msgId, System.currentTimeMillis()) == null;
    }

    private static String abbreviate(String text) {
        return text == null || text.length() <= 200 ? text : text.substring(0, 200) + "...";
    }

    private static void sleep(long seconds) {
        try {
            Thread.sleep(seconds * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @PreDestroy
    public void close() {
        closing = true;
        worker.shutdownNow();
        if (client != null) {
            try {
                client.disconnectForcibly(1_000, 1_000, false);
                client.close();
            } catch (Exception ignored) {
            }
        }
    }
}

