package dev.ifrs.meeplehub.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "categories")
public class Category extends PanacheEntity {

    @Column(name = "name", nullable = false, unique = true, length = 80)
    public String name;
}
