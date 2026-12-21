package com.his.platform.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.platform.dto.IcdLedgerPageQueryDTO;
import com.his.platform.dto.IcdMappingImportDTO;
import com.his.platform.dto.IcdMappingPageQueryDTO;
import com.his.platform.dto.IcdMappingPendingPageQueryDTO;
import com.his.platform.dto.IcdMappingUpsertDTO;
import com.his.platform.entity.SysIcdMapping;
import com.his.platform.vo.IcdCoverageVO;
import com.his.platform.vo.IcdLedgerVO;
import com.his.platform.vo.IcdMappingImportVO;
import com.his.platform.vo.IcdMappingListVO;
import com.his.platform.vo.IcdMappingPendingVO;

import java.util.List;

/**
 * ICD 医保贯标对照服务。
 *
 * <p>本服务只回答「这条临床码对应哪条/哪几条医保码」，不做换码动作：
 * 换码发生在各业务模块（结算清单生成、报盘），跨模块统一经
 * {@code SystemFacadeService#resolveIcdStd} 端口调用，避免各模块自己查本表。
 */
public interface IcdStdMappingService {

    /**
     * 编码字典页「医保对照」页签分页查询。
     */
    IPage<IcdMappingListVO> listPage(IcdMappingPageQueryDTO query);

    /**
     * 待维护清单：首页真实在用、但还没维护对照的码，按使用次数倒排。
     */
    IPage<IcdMappingPendingVO> pendingPage(IcdMappingPendingPageQueryDTO query);

    /**
     * 码表全量台账：逐条列出码表里的码，右侧挂对照，未维护的 mappingId 为空。
     *
     * <p>「待维护」只给今天该做的几条，本方法回答「整张表还差多少」。
     */
    IPage<IcdLedgerVO> ledgerPage(IcdLedgerPageQueryDTO query);

    /**
     * 诊断与手术两张码表的对照覆盖率。
     */
    List<IcdCoverageVO> coverage();

    /**
     * 新增/修改一条对照；新增时按码表回填码名称快照。
     *
     * @return 主键
     */
    Long upsert(IcdMappingUpsertDTO dto);

    /**
     * 删除一条对照（物理删：唯一键不含 del_flag，见 Mapper 注释）。
     */
    void deleteById(Long id);

    /**
     * 批量导入对照（文本 CSV，每行「临床码,医保码[,关系]」）。
     *
     * <p>逐条录入撑不起 6 万条码表，医保局下发的对照表只能靠批量落库；
     * 不在码表里的临床码不阻断整批，单独回给编码员核对。
     */
    IcdMappingImportVO importMapping(IcdMappingImportDTO dto);

    /**
     * 取一条临床码已核对的全部对照行（一对多时多行）。
     *
     * <p>候选待核行不参与：候选是系统按格式扫出来的建议，未经人核对不得用于报盘。
     */
    List<SysIcdMapping> resolve(Integer srcKind, String srcCode);

    /**
     * 对照表变更后让解析缓存立即失效。
     */
    void refreshCache();
}
