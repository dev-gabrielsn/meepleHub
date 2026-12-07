package dev.ifrs.meeplehub.collection.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "users")
public class User extends PanacheEntity {

    @Column(name = "username", nullable = false, unique = true, length = 80)
    public String username;

    @Column(name = "email", nullable = false, unique = true, length = 200)
    public String email;

    @JsonIgnore
    @Column(name = "password", nullable = false, length = 100)
    public String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    public Role role;
}
