package dev.ifrs.meeplehub.session.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import dev.ifrs.meeplehub.session.client.CatalogGateway;
import dev.ifrs.meeplehub.session.client.CollectionGateway;
import dev.ifrs.meeplehub.session.dto.PlayerRequest;
import dev.ifrs.meeplehub.session.dto.PlayerResponse;
import dev.ifrs.meeplehub.session.dto.PlayerUpdateRequest;
import dev.ifrs.meeplehub.session.dto.SessionRequest;
import dev.ifrs.meeplehub.session.dto.SessionResponse;
import dev.ifrs.meeplehub.session.dto.SessionUpdateRequest;
import dev.ifrs.meeplehub.session.dto.StatisticsResponse;
import dev.ifrs.meeplehub.session.entity.GameSession;
import dev.ifrs.meeplehub.session.entity.SessionPlayer;
import dev.ifrs.meeplehub.session.exception.BadRequestException;
import dev.ifrs.meeplehub.session.exception.ConflictException;
import dev.ifrs.meeplehub.session.exception.NotFoundException;
import dev.ifrs.meeplehub.session.observability.ServiceMetrics;

@ApplicationScoped
public class SessionService {

    private static final Logger LOG = Logger.getLogger(SessionService.class);
    private static final String DUPLICATE_PLAYER = "Participante repetido na mesma partida.";

    @Inject
    Ownership ownership;

    @Inject
    CatalogGateway catalogGateway;

    @Inject
    CollectionGateway collectionGateway;

    @Inject
    ServiceMetrics metrics;

    @Transactional
    public SessionResponse create(SessionRequest request) {
        rejectFuture(request.playedAt);
        rejectNegativeDuration(request.duration);
        rejectEmptyPlayers(request.players);
        rejectDuplicatePlayers(request.players);
        long ownerId = ownership.currentUserId();
        catalogGateway.requireGame(request.gameId);
        collectionGateway.requireOwnedOrPlayed(ownerId, request.gameId);
        for (PlayerRequest player : request.players) {
            collectionGateway.requireUser(player.userId);
        }
        GameSession session = new GameSession();
        session.gameId = request.gameId;
        session.ownerId = ownerId;
        session.playedAt = request.playedAt.withOffsetSameInstant(ZoneOffset.UTC);
        session.duration = request.duration;
        session.location = request.location;
        session.notes = request.notes;
        for (PlayerRequest playerRequest : request.players) {
            session.players.add(newPlayer(session, playerRequest));
        }
        session.persist();
        LOG.infof("Partida registrada id=%d", session.id);
        metrics.operation("create-session");
        return toResponse(session);
    }

    @Transactional
    public SessionResponse get(Long id) {
        return toResponse(requireSession(id));
    }

    @Transactional
    public SessionResponse update(Long id, SessionUpdateRequest request) {
        GameSession session = requireSession(id);
        ownership.requireSessionOwner(session.ownerId);
        rejectFuture(request.playedAt);
        rejectNegativeDuration(request.duration);
        session.playedAt = request.playedAt.withOffsetSameInstant(ZoneOffset.UTC);
        session.duration = request.duration;
        session.location = request.location;
        session.notes = request.notes;
        LOG.infof("Atualização de partida concluída id=%d", id);
        metrics.operation("update-session");
        return toResponse(session);
    }

    @Transactional
    public void delete(Long id) {
        GameSession session = requireSession(id);
        ownership.requireSessionOwner(session.ownerId);
        session.delete();
        LOG.infof("Remoção de partida concluída id=%d", id);
        metrics.operation("delete-session");
    }

    @Transactional
    public List<SessionResponse> listByOwner(Long userId) {
        ownership.requireSelf(userId);
        return GameSession.listByOwner(userId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public List<SessionResponse> listByGame(Long gameId) {
        return GameSession.listByGame(gameId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public PlayerResponse addPlayer(Long sessionId, PlayerRequest request) {
        GameSession session = requireSession(sessionId);
        ownership.requireSessionOwner(session.ownerId);
        if (SessionPlayer.findBySessionAndUser(sessionId, request.userId) != null) {
            throw new ConflictException(DUPLICATE_PLAYER);
        }
        collectionGateway.requireUser(request.userId);
        SessionPlayer player = newPlayer(session, request);
        player.persist();
        session.players.add(player);
        LOG.infof("Participante incluído id=%d", player.id);
        metrics.operation("add-player");
        return toPlayer(player);
    }

    @Transactional
    public List<PlayerResponse> listPlayers(Long sessionId) {
        GameSession session = requireSession(sessionId);
        return session.players.stream().map(this::toPlayer).toList();
    }

    @Transactional
    public PlayerResponse updatePlayer(Long sessionId, Long playerId, PlayerUpdateRequest request) {
        GameSession session = requireSession(sessionId);
        ownership.requireSessionOwner(session.ownerId);
        SessionPlayer player = requirePlayer(session, playerId);
        player.score = request.score;
        player.position = request.position;
        player.winner = request.winner;
        LOG.infof("Participante atualizado id=%d", playerId);
        metrics.operation("update-player");
        return toPlayer(player);
    }

    @Transactional
    public StatisticsResponse statistics(Long userId) {
        ownership.requireSelf(userId);
        List<SessionPlayer> rows = SessionPlayer.listByUser(userId);
        StatisticsResponse response = new StatisticsResponse();
        response.winRate = BigDecimal.ZERO.setScale(4);
        response.averageDurationMinutes = BigDecimal.ZERO.setScale(4);
        if (rows.isEmpty()) {
            return finishStatistics(userId, response);
        }
        long wins = 0;
        long durationSum = 0;
        Set<Long> games = new HashSet<>();
        Map<Long, Long> counts = new HashMap<>();
        for (SessionPlayer row : rows) {
            if (row.winner) {
                wins++;
            }
            durationSum += row.session.duration;
            Long gameId = row.session.gameId;
            games.add(gameId);
            counts.merge(gameId, 1L, Long::sum);
        }
        long sessions = rows.size();
        long losses = sessions - wins;
        response.sessions = sessions;
        response.distinctGames = games.size();
        response.wins = wins;
        response.losses = losses;
        long decided = wins + losses;
        response.winRate = decided == 0
                ? BigDecimal.ZERO.setScale(4)
                : BigDecimal.valueOf(wins).divide(BigDecimal.valueOf(decided), 4, RoundingMode.HALF_UP);
        response.mostPlayedGameId = mostPlayed(counts);
        response.averageDurationMinutes = BigDecimal.valueOf(durationSum)
                .divide(BigDecimal.valueOf(sessions), 4, RoundingMode.HALF_UP);
        return finishStatistics(userId, response);
    }

    private StatisticsResponse finishStatistics(Long userId, StatisticsResponse response) {
        LOG.infof("Consulta de estatística concluída userId=%d", userId);
        metrics.operation("statistics");
        return response;
    }

    private Long mostPlayed(Map<Long, Long> counts) {
        Long mostPlayed = null;
        long best = -1;
        for (Map.Entry<Long, Long> entry : counts.entrySet()) {
            if (mostPlayed == null || entry.getValue() > best
                    || (entry.getValue() == best && entry.getKey() < mostPlayed)) {
                mostPlayed = entry.getKey();
                best = entry.getValue();
            }
        }
        return mostPlayed;
    }

    private SessionPlayer newPlayer(GameSession session, PlayerRequest request) {
        SessionPlayer player = new SessionPlayer();
        player.session = session;
        player.userId = request.userId;
        player.score = request.score;
        player.position = request.position;
        player.winner = request.winner;
        return player;
    }

    private GameSession requireSession(Long id) {
        GameSession session = GameSession.findById(id);
        if (session == null) {
            throw new NotFoundException("Partida não encontrada.");
        }
        return session;
    }

    private SessionPlayer requirePlayer(GameSession session, Long playerId) {
        for (SessionPlayer player : session.players) {
            if (player.id.equals(playerId)) {
                return player;
            }
        }
        throw new NotFoundException("Participante não encontrado.");
    }

    private void rejectFuture(OffsetDateTime playedAt) {
        if (playedAt != null && playedAt.isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
            throw new BadRequestException("A data da partida não pode estar no futuro.");
        }
    }

    private void rejectNegativeDuration(Integer duration) {
        if (duration != null && duration < 0) {
            throw new BadRequestException("duration deve ser maior ou igual a zero.");
        }
    }

    private void rejectEmptyPlayers(List<PlayerRequest> players) {
        if (players == null || players.isEmpty()) {
            throw new BadRequestException("A partida precisa de ao menos um participante.");
        }
    }

    private void rejectDuplicatePlayers(List<PlayerRequest> players) {
        Set<Long> seen = new HashSet<>();
        for (PlayerRequest player : players) {
            if (player.userId != null && !seen.add(player.userId)) {
                throw new ConflictException(DUPLICATE_PLAYER);
            }
        }
    }

    private SessionResponse toResponse(GameSession session) {
        SessionResponse response = new SessionResponse();
        response.id = session.id;
        response.gameId = session.gameId;
        response.ownerId = session.ownerId;
        response.playedAt = session.playedAt;
        response.duration = session.duration;
        response.location = session.location;
        response.notes = session.notes;
        response.players = session.players.stream().map(this::toPlayer).toList();
        return response;
    }

    private PlayerResponse toPlayer(SessionPlayer player) {
        PlayerResponse response = new PlayerResponse();
        response.id = player.id;
        response.userId = player.userId;
        response.score = player.score;
        response.position = player.position;
        response.winner = player.winner;
        return response;
    }
}
