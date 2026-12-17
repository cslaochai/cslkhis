package com.his.common.constant;

/**
 * 临床规则否决项的响应体约定（门诊结诊、住院文书提交共用一套码值）。
 */
public interface SubmitVetoConst {

    /**
     * 响应体 code：业务被临床规则否决项拦下，等操作者决策（HTTP 状态仍是 200，本次什么都没落库）。
     *
     * <p>前端认这个码才知道「这不是错误，是要弹框让医生选『去修改』还是『仍要提交』」——
     * 带 forceSubmit=true 重发同一条请求即放行。
     */
    int QC_CONFIRM_CODE = 409;
}
