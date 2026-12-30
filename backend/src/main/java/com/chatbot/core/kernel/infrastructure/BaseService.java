package com.chatbot.core.kernel.infrastructure;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import com.chatbot.shared.utils.DateUtils;

public abstract class BaseService<T, ID, R extends BaseRepository<T, ID>> {

    protected final R repository;

    protected BaseService(R repository) {
        this.repository = repository;
    }

    @Transactional("sharedTransactionManager")
    public T save(T entity) {
        return repository.save(entity);
    }

    @Transactional("sharedTransactionManager")
    public List<T> saveAll(List<T> entities) {
        return repository.saveAll(entities);
    }

    @Transactional("sharedTransactionManager")
    public void deleteById(ID id) {
        repository.deleteById(id);
    }

    @Transactional("sharedTransactionManager")
    public void delete(T entity) {
        repository.delete(entity);
    }

    @Transactional("sharedTransactionManager")
    public void deleteAll(List<T> entities) {
        repository.deleteAll(entities);
    }

    @Transactional("sharedTransactionManager")
    public void softDelete(T entity) {
        repository.softDelete(entity);
    }

    @Transactional("sharedTransactionManager")
    public void softDeleteById(ID id) {
        repository.softDeleteById(id);
    }

    @Transactional("sharedTransactionManager")
    public void restore(T entity) {
        repository.restore(entity);
    }

    @Transactional("sharedTransactionManager")
    public void restoreById(ID id) {
        repository.restoreById(id);
    }

    public Optional<T> findById(ID id) {
        return repository.findById(id);
    }

    public Optional<T> findByIdAndActive(ID id) {
        return repository.findByIdAndActive(id);
    }

    public List<T> findAll() {
        return repository.findAll();
    }

    public List<T> findAllActive() {
        return repository.findAllActive();
    }

    public Page<T> findAll(Pageable pageable) {
        return repository.findAll(pageable);
    }

    public Page<T> findAllActive(Pageable pageable) {
        return repository.findAllActive(pageable);
    }

    public List<T> findAllDeleted() {
        return repository.findAllDeleted();
    }

    public boolean existsById(ID id) {
        return repository.existsById(id);
    }

    public boolean existsByIdAndActive(ID id) {
        return repository.existsByIdAndActive(id);
    }

    public long count() {
        return repository.count();
    }

    public long countActive() {
        return repository.countActive();
    }

    @Transactional("sharedTransactionManager")
    public void deleteInactive() {
        repository.deleteInactive();
    }

    protected abstract void validateEntity(T entity);

    protected void validateId(ID id) {
        if (id == null) {
            throw new IllegalArgumentException("ID cannot be null");
        }
    }

    protected T requireEntity(Optional<T> optional) {
        return optional.orElseThrow(() -> 
            new RuntimeException("Entity not found"));
    }

    protected T requireEntity(ID id) {
        return requireEntity(findById(id));
    }

    protected T requireActiveEntity(ID id) {
        return requireEntity(findByIdAndActive(id));
    }

    protected boolean isActive(T entity) {
        return entity instanceof BaseTenantEntity && !((BaseTenantEntity) entity).getIsDeleted();
    }

    protected void setActive(T entity, boolean active) {
        if (entity instanceof BaseTenantEntity) {
            ((BaseTenantEntity) entity).setIsDeleted(!active);
        }
    }

    protected void activate(T entity) {
        setActive(entity, true);
    }

    protected void deactivate(T entity) {
        setActive(entity, false);
    }

    protected void updateAuditFields(T entity, String updatedBy) {
        if (entity instanceof AuditEntity) {
            AuditEntity auditEntity = (AuditEntity) entity;
            auditEntity.setUpdatedBy(updatedBy);
            auditEntity.setUpdatedAt(com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime());
        }
    }

    protected void createAuditFields(T entity, String createdBy) {
        if (entity instanceof AuditEntity) {
            AuditEntity auditEntity = (AuditEntity) entity;
            auditEntity.setCreatedBy(createdBy);
            auditEntity.setCreatedAt(com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime());
            auditEntity.setUpdatedBy(createdBy);
            auditEntity.setUpdatedAt(com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime());
        }
    }

    @Transactional("sharedTransactionManager")
    public T create(T entity, String createdBy) {
        validateEntity(entity);
        createAuditFields(entity, createdBy);
        return save(entity);
    }

    @Transactional("sharedTransactionManager")
    public T update(T entity, String updatedBy) {
        validateEntity(entity);
        updateAuditFields(entity, updatedBy);
        return save(entity);
    }

    @Transactional("sharedTransactionManager")
    public T createOrUpdate(T entity, String userId) {
        validateEntity(entity);
        if (entity instanceof BaseTenantEntity) {
            BaseTenantEntity baseEntity = (BaseTenantEntity) entity;
            if (baseEntity.getId() == null) {
                return create(entity, userId);
            } else {
                return update(entity, userId);
            }
        } else {
            return repository.save(entity);
        }
    }
}
