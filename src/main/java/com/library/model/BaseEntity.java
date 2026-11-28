package com.library.model;

import com.library.util.DateUtil;

import java.util.Objects;

/**
 * Abstract base entity providing common identity and timestamp metadata.
 * Demonstrates abstraction and inheritance across domain models.
 */
public abstract class BaseEntity {

    private long id;
    private String createdAt;

    protected BaseEntity() {
        this.createdAt = DateUtil.nowTimestamp();
    }

    protected BaseEntity(long id, String createdAt) {
        this.id = id;
        this.createdAt = (createdAt == null || createdAt.isBlank())
                ? DateUtil.nowTimestamp()
                : createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Subclasses must provide a human-readable summary of the entity.
     */
    public abstract String getDisplaySummary();

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        BaseEntity that = (BaseEntity) o;
        return id > 0 && id == that.id;
    }

    @Override
    public int hashCode() {
        return id > 0 ? Objects.hash(getClass(), id) : System.identityHashCode(this);
    }
}
