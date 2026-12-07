package dev.ifrs.meeplehub.catalog.dto;

import java.util.List;

public class GameResponse {

    public Long id;
    public String title;
    public String description;
    public Integer year;
    public Integer minPlayers;
    public Integer maxPlayers;
    public Integer minPlayTime;
    public Integer maxPlayTime;
    public Integer ageRating;
    public String publisher;
    public List<CategoryResponse> categories;
}
