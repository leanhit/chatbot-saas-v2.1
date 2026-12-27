package com.chatbot.core.app.registry.service;

import lombok.RequiredArgsConstructor;
import com.chatbot.core.app.registry.dto.AppResponse;
import com.chatbot.core.app.registry.dto.RegisterAppRequest;
import com.chatbot.core.app.registry.model.AppRegistry;
import com.chatbot.core.app.registry.model.AppStatus;
import com.chatbot.core.app.registry.repository.AppRegistryRepository;
import com.chatbot.core.app.registry.mapper.AppRegistryMapper;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.shared.exceptions.ValidationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(transactionManager = "tenantTransactionManager")
public @RequiredArgsConstructor
class AppRegistryService {
    

    private final AppRegistryRepository appRegistryRepository;
    private final AppRegistryMapper appRegistryMapper;
    
    public AppResponse registerApp(RegisterAppRequest request, Long createdBy) {
        // Check if app name already exists
        if (appRegistryRepository.existsByName(request.name())) {
            throw new ValidationException("App with name '" + request.name() + "' already exists");
        }
        
        AppRegistry app = new AppRegistry();
        app.setName(request.name());
        app.setDisplayName(request.displayName());
        app.setDescription(request.description());
        app.setAppType(request.appType());
        app.setVersion(request.version());
        app.setApiEndpoint(request.apiEndpoint());
        app.setWebhookUrl(request.webhookUrl());
        app.setConfigSchema(request.configSchema());
        app.setDefaultConfig(request.defaultConfig());
        app.setIsPublic(request.isPublic());
        app.setCreatedBy(String.valueOf(createdBy));
        
        AppRegistry savedApp = appRegistryRepository.save(app);
        return appRegistryMapper.toResponse(savedApp);
    }
    
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public AppResponse getAppById(Long id) {
        AppRegistry app = appRegistryRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("App not found with id: " + id));
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId != null
                && !Boolean.TRUE.equals(app.getIsPublic())
                && (app.getTenantId() == null || !app.getTenantId().equals(tenantId))) {
            throw new ResourceNotFoundException("App not found with id: " + id);
        }
        return appRegistryMapper.toResponse(app);
    }
    
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public AppResponse getAppByName(String name) {
        AppRegistry app = appRegistryRepository.findByName(name)
            .orElseThrow(() -> new ResourceNotFoundException("App not found with name: " + name));
        return appRegistryMapper.toResponse(app);
    }
    
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public Page<AppResponse> searchApps(String name, String appType, String status, Boolean isActive, Pageable pageable) {
        return appRegistryRepository.searchApps(name, 
            appType != null ? com.chatbot.core.app.registry.model.AppType.valueOf(appType.toUpperCase()) : null,
            status != null ? AppStatus.valueOf(status.toUpperCase()) : null,
            isActive, pageable)
            .map(appRegistryMapper::toResponse);
    }
    
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public List<AppResponse> getAppsByType(String appType) {
        List<AppRegistry> apps = appRegistryRepository.findByAppType(
            com.chatbot.core.app.registry.model.AppType.valueOf(appType.toUpperCase()));
        return apps.stream().map(appRegistryMapper::toResponse).collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public List<AppResponse> getActiveApps() {
        List<AppRegistry> apps = appRegistryRepository.findByIsActive(true);
        return apps.stream().map(appRegistryMapper::toResponse).collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public List<AppResponse> getPublicApps() {
        List<AppRegistry> apps = appRegistryRepository.findByIsPublic(true);
        return apps.stream().map(appRegistryMapper::toResponse).collect(Collectors.toList());
    }
    
    public AppResponse updateApp(Long id, RegisterAppRequest request, Long updatedBy) {
        AppRegistry existingApp = appRegistryRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("App not found with id: " + id));
        
        // Check if name is being changed and if new name already exists
        if (!existingApp.getName().equals(request.name()) &&
            appRegistryRepository.existsByNameAndIdNot(request.name(), id)) {
            throw new ValidationException("App with name '" + request.name() + "' already exists");
        }
        
        existingApp.setName(request.name());
        existingApp.setDisplayName(request.displayName());
        existingApp.setDescription(request.description());
        existingApp.setAppType(request.appType());
        existingApp.setVersion(request.version());
        existingApp.setApiEndpoint(request.apiEndpoint());
        existingApp.setWebhookUrl(request.webhookUrl());
        existingApp.setConfigSchema(request.configSchema());
        existingApp.setDefaultConfig(request.defaultConfig());
        existingApp.setIsPublic(request.isPublic());
        existingApp.setUpdatedBy(String.valueOf(updatedBy));
        
        AppRegistry updatedApp = appRegistryRepository.save(existingApp);
        return appRegistryMapper.toResponse(updatedApp);
    }
    
    public AppResponse updateAppStatus(Long id, AppStatus status, Long updatedBy) {
        AppRegistry app = appRegistryRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("App not found with id: " + id));
        
        app.setStatus(status);
        app.setUpdatedBy(String.valueOf(updatedBy));
        
        AppRegistry updatedApp = appRegistryRepository.save(app);
        return appRegistryMapper.toResponse(updatedApp);
    }
    
    public void deleteApp(Long id) {
        if (!appRegistryRepository.existsById(id)) {
            throw new ResourceNotFoundException("App not found with id: " + id);
        }
        appRegistryRepository.deleteById(id);
    }
    
    public AppResponse toggleAppActivation(Long id, Boolean isActive, Long updatedBy) {
        AppRegistry app = appRegistryRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("App not found with id: " + id));
        
        app.setIsActive(isActive);
        app.setUpdatedBy(String.valueOf(updatedBy));
        
        AppRegistry updatedApp = appRegistryRepository.save(app);
        return appRegistryMapper.toResponse(updatedApp);
    }
}
