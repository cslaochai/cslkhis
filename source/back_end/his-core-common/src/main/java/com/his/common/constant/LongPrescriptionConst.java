package com.his.common.constant;

/**
 * 长期处方法定界线（《长期处方管理规范（试行）》国卫办医发〔2021〕17 号第十一条；
 * 湖南省长期处方管理实施细则 湘卫医发〔2024〕1 号第五条）。
 *
 * <p>集中一处的原因：开方侧（天数上限 + 是否要患者签字）与审方侧（超几天要专项核对）
 * 判断的是同一条法线，分散在各自类里写死迟早漂移成「医生端 84、药师端 90」。
 */
public final class LongPrescriptionConst {

    /** 长处方常规处方量上限：4 周 */
    public static final int NORMAL_DAYS = 28;

    /** 长处方最长天数：12 周 */
    public static final int MAX_DAYS = 84;

    private LongPrescriptionConst() {
    }
}
