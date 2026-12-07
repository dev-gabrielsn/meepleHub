package dev.ifrs.meeplehub.catalog.entity;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import io.quarkus.hibernate.orm.panache.PanacheEntity;

@Entity
@Table(name = "games")
public class Game extends PanacheEntity {

    @Column(name = "title", nullable = false, length = 200)
    public String title;

    @Column(name = "description", length = 4000)
    public String description;

    @Column(name = "release_year")
    public Integer year;

    @Column(name = "min_players", nullable = false)
    public Integer minPlayers;

    @Column(name = "max_players", nullable = false)
    public Integer maxPlayers;

    @Column(name = "min_play_time", nullable = false)
    public Integer minPlayTime;

    @Column(name = "max_play_time", nullable = false)
    public Integer maxPlayTime;

    @Column(name = "age_rating")
    public Integer ageRating;

    @Column(name = "publisher", length = 200)
    public String publisher;

    @ManyToMany
    @JoinTable(
            name = "game_categories",
            joinColumns = @JoinColumn(name = "game_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    public Set<Category> categories = new LinkedHashSet<>();

    public static List<Game> listByTitle() {
        return list("order by title");
    }

    public static List<Game> search(String titlePattern, Integer playerLow, Integer playerHigh, Integer maxPlayTime) {
        StringBuilder query = new StringBuilder("select g from Game g where 1 = 1");
        Map<String, Object> params = new HashMap<>();
        if (titlePattern != null) {
            query.append(" and lower(g.title) like :title");
            params.put("title", titlePattern);
        }
        if (playerLow != null && playerHigh != null) {
            query.append(" and g.minPlayers <= :playerHigh and g.maxPlayers >= :playerLow");
            params.put("playerLow", playerLow);
            params.put("playerHigh", playerHigh);
        }
        if (maxPlayTime != null) {
            query.append(" and g.maxPlayTime <= :maxPlayTime");
            params.put("maxPlayTime", maxPlayTime);
        }
        query.append(" order by g.title");
        return find(query.toString(), params).list();
    }
}
