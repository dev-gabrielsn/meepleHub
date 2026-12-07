package dev.ifrs.meeplehub.collection.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import dev.ifrs.meeplehub.collection.client.CatalogGateway;
import dev.ifrs.meeplehub.collection.dto.RatingRequest;
import dev.ifrs.meeplehub.collection.dto.RatingResponse;
import dev.ifrs.meeplehub.collection.dto.RatingUpdateRequest;
import dev.ifrs.meeplehub.collection.entity.Rating;
import dev.ifrs.meeplehub.collection.entity.User;
import dev.ifrs.meeplehub.collection.exception.ConflictException;
import dev.ifrs.meeplehub.collection.exception.NotFoundException;
import dev.ifrs.meeplehub.collection.observability.ServiceMetrics;

@ApplicationScoped
public class RatingService {

    private static final Logger LOG = Logger.getLogger(RatingService.class);

    @Inject
    Ownership ownership;

    @Inject
    CatalogGateway catalogGateway;

    @Inject
    ServiceMetrics metrics;

    @Transactional
    public RatingResponse create(Long userId, RatingRequest request) {
        ownership.requireSelf(userId);
        requireUser(userId);
        if (Rating.findByUserAndGame(userId, request.gameId) != null) {
            throw new ConflictException("O usuário já avaliou este jogo.");
        }
        catalogGateway.requireGame(request.gameId);
        Rating rating = new Rating();
        rating.userId = userId;
        rating.gameId = request.gameId;
        rating.score = request.score;
        rating.comment = request.comment;
        rating.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        rating.persist();
        LOG.infof("Avaliação registrada id=%d", rating.id);
        metrics.operation("create-rating");
        return toResponse(rating);
    }

    @Transactional
    public List<RatingResponse> listByUser(Long userId) {
        ownership.requireSelf(userId);
        requireUser(userId);
        return Rating.listByUser(userId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public List<RatingResponse> listByGame(Long gameId) {
        return Rating.listByGame(gameId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public RatingResponse update(Long id, RatingUpdateRequest request) {
        Rating rating = findRequired(id);
        ownership.requireRatingAuthor(rating.userId);
        rating.score = request.score;
        rating.comment = request.comment;
        LOG.infof("Atualização de avaliação concluída id=%d", id);
        metrics.operation("update-rating");
        return toResponse(rating);
    }

    @Transactional
    public void delete(Long id) {
        Rating rating = findRequired(id);
        ownership.requireRatingAuthor(rating.userId);
        rating.delete();
        LOG.infof("Remoção de avaliação concluída id=%d", id);
        metrics.operation("delete-rating");
    }

    private Rating findRequired(Long id) {
        Rating rating = Rating.findById(id);
        if (rating == null) {
            throw new NotFoundException("Avaliação não encontrada.");
        }
        return rating;
    }

    private void requireUser(Long userId) {
        if (User.findById(userId) == null) {
            throw new NotFoundException("Usuário não encontrado.");
        }
    }

    private RatingResponse toResponse(Rating rating) {
        RatingResponse response = new RatingResponse();
        response.id = rating.id;
        response.userId = rating.userId;
        response.gameId = rating.gameId;
        response.score = rating.score;
        response.comment = rating.comment;
        response.createdAt = rating.createdAt;
        return response;
    }
}
