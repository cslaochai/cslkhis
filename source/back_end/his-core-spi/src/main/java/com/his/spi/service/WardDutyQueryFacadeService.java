package com.his.spi.service;

import com.his.spi.vo.WardPatientDutyVO;

import java.util.List;

/**
 * 病区责任归属取数端口（纯读，只依赖宿主模块 mapper）。
 *
 * <p>供病室门牌、床头卡等展示场景使用：房间/床位只是空间，责任跟患者走。
 */
public interface WardDutyQueryFacadeService {

    /**
     * 病区内在院患者的当前责任归属（按患者维度返回，床位/房间由调用方自行归并）
     */
    List<WardPatientDutyVO> currentDutyByWard(Long wardId);
}
