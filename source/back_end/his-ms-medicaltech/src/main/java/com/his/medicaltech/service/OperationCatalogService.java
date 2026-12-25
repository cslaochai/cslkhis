package com.his.medicaltech.service;

import com.his.common.base.PageResult;
import com.his.medicaltech.dto.OperationCatalogPageQueryDTO;
import com.his.medicaltech.dto.OperationCatalogUpsertDTO;
import com.his.medicaltech.vo.OperationCatalogVO;

import java.util.List;

/**
 * 手术分级管理目录：术式级别的唯一口径来源。
 *
 * <p>三、四级手术要「逐项授权」，授权明细里能选的术式、手术申请单能开的术式、闸门能判的级别，
 * 全部来自这份目录；少了它，逐项授权就没有可授的对象。
 */
public interface OperationCatalogService {

    /**
     * 目录分页（按编码、名称、级别、科室、限制类技术、状态筛选）。
     */
    PageResult<OperationCatalogVO> listPage(OperationCatalogPageQueryDTO query);

    /**
     * 目录选择列表：给授权明细的多选下拉用。
     *
     * @param authCategory   授权类别（只有 1-手术 才走手术目录；其他类别返回空）
     * @param maxLevel       只返回级别不超过该上限的术式（不传=不限）
     * @param deptId         只返回该科室可开展的术式（不传=不限）
     * @param includeStopped 是否包含已停用术式（默认不含）
     */
    List<OperationCatalogVO> selectList(Integer authCategory, Integer maxLevel, Long deptId, Boolean includeStopped);

    /**
     * 目录详情
     */
    OperationCatalogVO getById(Long id);

    /**
     * 新增或修改一条目录。
     *
     * <p>改级别会影响已经按旧级别授出去的明细，所以：把术式改到更高级别时，要求该术式上不能还有
     * 级别不够的生效授权（否则改完就变成「授权不够却在做」）。
     */
    void upsert(OperationCatalogUpsertDTO dto);

    /**
     * 停用/启用一条目录（停用后不许开单、不再纳入新授权）。
     */
    void changeStatus(Long id, Integer status);

    /**
     * 该科室在指定级别上限内可开展的术式编码（启用中的）：存量授权回填术式明细用它。
     *
     * @param deptId   科室ID（为空=只取全院通用术式）
     * @param maxLevel 级别上限（为空=不限）
     */
    List<String> codesForDept(Long deptId, Integer maxLevel);

    /**
     * 术式在目录里的级别（1~4）。编码为空、目录没有、已停用都返回 null。
     * <p>手术域开单校验与排台闸门都问这一句，级别口径只在这里。
     */
    Integer levelOf(String itemCode);

    /**
     * 术式在目录里的名称；目录没有返回 null。
     */
    String nameOf(String itemCode);

    /**
     * 该科室是否在术式的「可开展科室」范围内（目录未限科室视为全院通用）。
     */
    boolean deptAllowed(String itemCode, Long deptId);

    /**
     * 术式挂的默认器械包编码（逗号分隔）。编码为空、目录没有、已停用、没挂包都返回 null。
     *
     * <p>排台定版时按这句带出器械包需求单：手术域不知道包里装什么，只按目录配置转述给供应室。
     */
    String packTemplateIdsOf(String itemCode);

    /**
     * 按术式名称反查默认器械包编码（历史单只填名称、编码为空的兜底）。
     */
    String packTemplateIdsByName(String itemName);
}
