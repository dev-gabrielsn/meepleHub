package dev.ifrs.meeplehub.session.entity;

import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "session_players", uniqueConstraints = @UniqueConstraint(name = "uk_session_player_user", columnNames = {
        "session_id", "user_id" }))
public class SessionPlayer extends PanacheEntity {

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    public GameSession session;

    @Column(name = "user_id", nullable = false)
    public Long userId;

    @Column(name = "score")
    public Integer score;

    @Column(name = "position")
    public Integer position;

    @Column(name = "winner", nullable = false)
    public boolean winner;

    public static List<SessionPlayer> listByUser(Long userId) {
        return list("userId = ?1", userId);
    }

    public static SessionPlayer findBySessionAndUser(Long sessionId, Long userId) {
        return find("session.id = ?1 and userId = ?2", sessionId, userId).firstResult();
    }
}
