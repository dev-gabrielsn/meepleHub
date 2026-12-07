package dev.ifrs.meeplehub.catalog.service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import dev.ifrs.meeplehub.catalog.dto.GameRequest;
import dev.ifrs.meeplehub.catalog.dto.GameResponse;
import dev.ifrs.meeplehub.catalog.entity.Game;
import dev.ifrs.meeplehub.catalog.exception.BadRequestException;
import dev.ifrs.meeplehub.catalog.exception.NotFoundException;
import dev.ifrs.meeplehub.catalog.observability.ServiceMetrics;

@ApplicationScoped
public class GameService {

    private static final Logger LOG = Logger.getLogger(GameService.class);

    @Inject
    CategoryService categoryService;

    @Inject
    ServiceMetrics metrics;

    @Transactional
    public GameResponse create(GameRequest request) {
        validateRanges(request);
        Game game = new Game();
        apply(game, request);
        game.persist();
        LOG.infof("Cadastro de jogo concluído id=%d", game.id);
        metrics.operation("create-game");
        return toResponse(game);
    }

    @Transactional
    public List<GameResponse> list() {
        return Game.listByTitle().stream().map(this::toResponse).toList();
    }

    @Transactional
    public GameResponse get(Long id) {
        return toResponse(findRequired(id));
    }

    @Transactional
    public GameResponse update(Long id, GameRequest request) {
        validateRanges(request);
        Game game = findRequired(id);
        apply(game, request);
        LOG.infof("Atualização de jogo concluída id=%d", id);
        metrics.operation("update-game");
        return toResponse(game);
    }

    @Transactional
    public void delete(Long id) {
        findRequired(id).delete();
        LOG.infof("Remoção de jogo concluída id=%d", id);
        metrics.operation("delete-game");
    }

    @Transactional
    public List<GameResponse> search(String title, Integer minPlayers, Integer maxPlayers, Integer maxPlayTime) {
        String normalizedTitle = title == null ? null : title.trim();
        boolean hasTitle = normalizedTitle != null && !normalizedTitle.isEmpty();
        boolean hasMin = minPlayers != null;
        boolean hasMax = maxPlayers != null;
        boolean hasDuration = maxPlayTime != null;
        if (!hasTitle && !hasMin && !hasMax && !hasDuration) {
            throw new BadRequestException("Informe ao menos um parâmetro de pesquisa.");
        }
        if (hasMin && hasMax && minPlayers > maxPlayers) {
            throw new BadRequestException("minPlayers não pode ser maior que maxPlayers.");
        }

        Integer playerLow = null;
        Integer playerHigh = null;
        if (hasMin && hasMax) {
            playerLow = minPlayers;
            playerHigh = maxPlayers;
        } else if (hasMin || hasMax) {
            int exact = hasMin ? minPlayers : maxPlayers;
            playerLow = exact;
            playerHigh = exact;
        }

        String titlePattern = hasTitle ? "%" + normalizedTitle.toLowerCase(Locale.ROOT) + "%" : null;
        return Game.search(titlePattern, playerLow, playerHigh, maxPlayTime).stream()
                .map(this::toResponse)
                .toList();
    }

    private void validateRanges(GameRequest request) {
        if (request.maxPlayers < request.minPlayers) {
            throw new BadRequestException("maxPlayers deve ser maior ou igual a minPlayers.");
        }
        if (request.maxPlayTime < request.minPlayTime) {
            throw new BadRequestException("maxPlayTime deve ser maior ou igual a minPlayTime.");
        }
    }

    private void apply(Game game, GameRequest request) {
        game.title = request.title;
        game.description = request.description;
        game.year = request.year;
        game.minPlayers = request.minPlayers;
        game.maxPlayers = request.maxPlayers;
        game.minPlayTime = request.minPlayTime;
        game.maxPlayTime = request.maxPlayTime;
        game.ageRating = request.ageRating;
        game.publisher = request.publisher;
        game.categories.clear();
        game.categories.addAll(categoryService.resolve(request.categories));
    }

    private Game findRequired(Long id) {
        Game game = Game.findById(id);
        if (game == null) {
            throw new NotFoundException("Jogo não encontrado.");
        }
        return game;
    }

    private GameResponse toResponse(Game game) {
        GameResponse response = new GameResponse();
        response.id = game.id;
        response.title = game.title;
        response.description = game.description;
        response.year = game.year;
        response.minPlayers = game.minPlayers;
        response.maxPlayers = game.maxPlayers;
        response.minPlayTime = game.minPlayTime;
        response.maxPlayTime = game.maxPlayTime;
        response.ageRating = game.ageRating;
        response.publisher = game.publisher;
        response.categories = game.categories.stream()
                .sorted(Comparator.comparing(category -> category.name))
                .map(CategoryService::toResponse)
                .toList();
        return response;
    }
}
