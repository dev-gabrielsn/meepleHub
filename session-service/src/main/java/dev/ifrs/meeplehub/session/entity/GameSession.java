package dev.ifrs.meeplehub.session.entity;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "game_sessions")
public class GameSession extends PanacheEntity {

    @Column(name = "game_id", nullable = false)
    public Long gameId;

    @Column(name = "owner_id", nullable = false)
    public Long ownerId;

    @Column(name = "played_at", nullable = false)
    public OffsetDateTime playedAt;

    @Column(name = "duration", nullable = false)
    public Integer duration;

    @Column(name = "location", length = 200)
    public String location;

    @Column(name = "notes", length = 2000)
    public String notes;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    public List<SessionPlayer> players = new ArrayList<>();

    public static List<GameSession> listByOwner(Long ownerId) {
        return list("ownerId = ?1 order by playedAt, id", ownerId);
    }

    public static List<GameSession> listByGame(Long gameId) {
        return list("gameId = ?1 order by playedAt, id", gameId);
    }
}
