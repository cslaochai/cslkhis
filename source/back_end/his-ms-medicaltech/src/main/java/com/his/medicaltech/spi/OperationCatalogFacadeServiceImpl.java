package com.his.medicaltech.spi;

import com.his.medicaltech.service.OperationCatalogService;
import com.his.spi.service.OperationCatalogFacadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 手术分级管理目录端口实现：转调医技域（医务科口径）的目录服务。
 */
@Service
@RequiredArgsConstructor
public class OperationCatalogFacadeServiceImpl implements OperationCatalogFacadeService {

    private final OperationCatalogService operationCatalogService;

    @Override
    public Integer levelOf(String itemCode) {
        return operationCatalogService.levelOf(itemCode);
    }

    @Override
    public String nameOf(String itemCode) {
        return operationCatalogService.nameOf(itemCode);
    }

    @Override
    public boolean deptAllowed(String itemCode, Long deptId) {
        return operationCatalogService.deptAllowed(itemCode, deptId);
    }

    @Override
    public String packTemplateIdsOf(String itemCode) {
        return operationCatalogService.packTemplateIdsOf(itemCode);
    }

    @Override
    public String packTemplateIdsByName(String itemName) {
        return operationCatalogService.packTemplateIdsByName(itemName);
    }
}
