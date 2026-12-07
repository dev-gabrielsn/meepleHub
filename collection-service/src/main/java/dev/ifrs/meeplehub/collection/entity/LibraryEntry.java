package dev.ifrs.meeplehub.collection.entity;

import java.time.OffsetDateTime;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "library_entries", uniqueConstraints = @UniqueConstraint(name = "uk_library_user_game", columnNames = {
        "user_id", "game_id" }))
public class LibraryEntry extends PanacheEntity {

    @Column(name = "user_id", nullable = false)
    public Long userId;

    @Column(name = "game_id", nullable = false)
    public Long gameId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    public LibraryStatus status;

    @Column(name = "added_at", nullable = false)
    public OffsetDateTime addedAt;

    public static LibraryEntry findByUserAndGame(Long userId, Long gameId) {
        return find("userId = ?1 and gameId = ?2", userId, gameId).firstResult();
    }

    public static List<LibraryEntry> listByUser(Long userId) {
        return list("userId = ?1 order by addedAt, id", userId);
    }
}
