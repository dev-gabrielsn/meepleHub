package dev.ifrs.meeplehub.collection.entity;

import java.time.OffsetDateTime;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "ratings", uniqueConstraints = @UniqueConstraint(name = "uk_rating_user_game", columnNames = {
        "user_id", "game_id" }))
public class Rating extends PanacheEntity {

    @Column(name = "user_id", nullable = false)
    public Long userId;

    @Column(name = "game_id", nullable = false)
    public Long gameId;

    @Column(name = "score", nullable = false)
    public Integer score;

    @Column(name = "comment", length = 2000)
    public String comment;

    @Column(name = "created_at", nullable = false)
    public OffsetDateTime createdAt;

    public static Rating findByUserAndGame(Long userId, Long gameId) {
        return find("userId = ?1 and gameId = ?2", userId, gameId).firstResult();
    }

    public static List<Rating> listByUser(Long userId) {
        return list("userId = ?1 order by createdAt, id", userId);
    }

    public static List<Rating> listByGame(Long gameId) {
        return list("gameId = ?1 order by createdAt, id", gameId);
    }
}
