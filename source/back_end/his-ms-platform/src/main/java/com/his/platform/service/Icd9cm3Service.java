package com.his.platform.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.platform.dto.Icd9cm3PageQueryDTO;
import com.his.platform.dto.Icd9cm3UpsertDTO;
import com.his.platform.vo.Icd9cm3ListVO;
import com.his.platform.vo.SysIcd9cm3SelectListVO;

import java.util.List;

/**
 * 手术操作编码服务：ICD-9-CM-3 术式候选的检索收口 + 码表维护。
 */
public interface Icd9cm3Service {

    /**
     * 按编码或名称片段检索启用中的术式，前缀命中排在包含命中之前。
     *
     * @param keyword 编码或名称片段（空白时按维护顺序返回前若干条）
     * @param limit   返回条数上限
     */
    List<SysIcd9cm3SelectListVO> selectOptions(String keyword, int limit);

    /**
     * 编码字典页「手术操作」页签的分页查询，含停用行。
     */
    IPage<Icd9cm3ListVO> listPage(Icd9cm3PageQueryDTO query);

    /**
     * 新增或修改一条术式码（id 为空走新增），编码重复由服务端拦。
     *
     * @return 落库后的主键
     */
    Long upsert(Icd9cm3UpsertDTO dto);

    /**
     * 删除一条术式码（物理删，本表唯一键不含 del_flag）。
     */
    void deleteById(Long id);
}
