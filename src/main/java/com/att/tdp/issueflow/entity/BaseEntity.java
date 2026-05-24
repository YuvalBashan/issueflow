package com.att.tdp.issueflow.entity;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

// @MappedSuperclass means JPA will include these fields in each subclass's table,
// but will NOT create a separate "base_entity" table.
// Using @Getter/@Setter (not @Data) to avoid Lombok generating equals/hashCode
// based on all fields — JPA entities should only compare by ID.
@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
}
