package com.his.spi.service;

/**
 * 手术分级管理目录端口：给手术域问「这个术式是几级、本科室能不能做」。
 *
 * <p>目录的维护归医务科（his-ms-medicaltech），手术申请与排台只读它。两条链路共用一份目录，
 * 才不会出现申请单写二级、目录是四级这种降级开单：开单时的级别一律以本端口返回的目录级别为准。
 */
public interface OperationCatalogFacadeService {

    /**
     * 术式在目录里的级别（1~4）。
     *
     * @param itemCode 术式编码
     * @return 级别；编码为空、目录里没有、已停用都返回 null（调用方据此拒单，不能猜一个级别出来）
     */
    Integer levelOf(String itemCode);

    /**
     * 术式在目录里的名称（开单时按目录回填，防止同码不同名）。
     *
     * @return 名称；目录里没有返回 null
     */
    String nameOf(String itemCode);

    /**
     * 该科室是否在术式的「可开展科室」范围内。
     *
     * <p>目录没限科室（dept_scope 为空）视为全院通用；术式不存在时返回 false。
     *
     * @param itemCode 术式编码
     * @param deptId   申请科室ID
     */
    boolean deptAllowed(String itemCode, Long deptId);

    /**
     * 术式挂的默认器械包编码（逗号分隔）。没挂包、目录没有、已停用都返回 null。
     *
     * <p>消毒供应域按台次带出器械包需求时问这一句 —— 包里装什么归供应室，包编码挂哪个术式归医务科目录。
     *
     * @param itemCode 术式编码
     */
    String packTemplateIdsOf(String itemCode);

    /**
     * 按术式名称反查默认器械包编码。
     *
     * <p>历史手术单大量只填了术式名称、编码为空（排台造数与老数据都是这样），
     * 只按编码查会让备包任务整批落空，所以补一条按名称精确匹配的兜底。
     *
     * @param itemName 术式名称（与目录 item_name 精确比对）
     * @return 器械包编码；没匹配上返回 null
     */
    String packTemplateIdsByName(String itemName);
}
