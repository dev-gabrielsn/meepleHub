package dev.ifrs.meeplehub.collection.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import dev.ifrs.meeplehub.collection.client.CatalogGateway;
import dev.ifrs.meeplehub.collection.dto.LibraryEntryRequest;
import dev.ifrs.meeplehub.collection.dto.LibraryEntryResponse;
import dev.ifrs.meeplehub.collection.dto.LibraryStatusRequest;
import dev.ifrs.meeplehub.collection.entity.LibraryEntry;
import dev.ifrs.meeplehub.collection.entity.User;
import dev.ifrs.meeplehub.collection.exception.ConflictException;
import dev.ifrs.meeplehub.collection.exception.NotFoundException;
import dev.ifrs.meeplehub.collection.observability.ServiceMetrics;

@ApplicationScoped
public class LibraryService {

    private static final Logger LOG = Logger.getLogger(LibraryService.class);

    @Inject
    Ownership ownership;

    @Inject
    CatalogGateway catalogGateway;

    @Inject
    ServiceMetrics metrics;

    @Transactional
    public LibraryEntryResponse add(Long userId, LibraryEntryRequest request) {
        ownership.requireLibraryOwner(userId);
        requireUser(userId);
        if (LibraryEntry.findByUserAndGame(userId, request.gameId) != null) {
            throw new ConflictException("O usuário já possui este jogo na biblioteca.");
        }
        catalogGateway.requireGame(request.gameId);
        LibraryEntry entry = new LibraryEntry();
        entry.userId = userId;
        entry.gameId = request.gameId;
        entry.status = request.status;
        entry.addedAt = OffsetDateTime.now(ZoneOffset.UTC);
        entry.persist();
        LOG.infof("Inclusão na biblioteca concluída userId=%d gameId=%d", userId, request.gameId);
        metrics.operation("add-library");
        return toResponse(entry);
    }

    @Transactional
    public List<LibraryEntryResponse> list(Long userId) {
        ownership.requireLibraryOwner(userId);
        requireUser(userId);
        return LibraryEntry.listByUser(userId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public LibraryEntryResponse get(Long userId, Long gameId) {
        ownership.requireLibraryOwner(userId);
        requireUser(userId);
        return toResponse(findRequired(userId, gameId));
    }

    @Transactional
    public LibraryEntryResponse updateStatus(Long userId, Long gameId, LibraryStatusRequest request) {
        ownership.requireLibraryOwner(userId);
        requireUser(userId);
        LibraryEntry entry = findRequired(userId, gameId);
        entry.status = request.status;
        LOG.infof("Atualização de biblioteca concluída userId=%d gameId=%d", userId, gameId);
        metrics.operation("update-library");
        return toResponse(entry);
    }

    @Transactional
    public void delete(Long userId, Long gameId) {
        ownership.requireLibraryOwner(userId);
        requireUser(userId);
        findRequired(userId, gameId).delete();
        LOG.infof("Remoção da biblioteca concluída userId=%d gameId=%d", userId, gameId);
        metrics.operation("delete-library");
    }

    private LibraryEntry findRequired(Long userId, Long gameId) {
        LibraryEntry entry = LibraryEntry.findByUserAndGame(userId, gameId);
        if (entry == null) {
            throw new NotFoundException("Jogo não encontrado na biblioteca.");
        }
        return entry;
    }

    private void requireUser(Long userId) {
        if (User.findById(userId) == null) {
            throw new NotFoundException("Usuário não encontrado.");
        }
    }

    private LibraryEntryResponse toResponse(LibraryEntry entry) {
        LibraryEntryResponse response = new LibraryEntryResponse();
        response.id = entry.id;
        response.userId = entry.userId;
        response.gameId = entry.gameId;
        response.status = entry.status.name();
        response.addedAt = entry.addedAt;
        return response;
    }
}
