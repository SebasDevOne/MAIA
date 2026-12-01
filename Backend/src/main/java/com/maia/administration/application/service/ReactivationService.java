package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.out.ArchiveRepositoryPort;
import com.maia.administration.domain.model.ArchivedRecord;
import com.maia.administration.domain.model.ArchivedResource;
import java.util.List;

/** Deshace el borrado logico (HU-07) sin perder el historial. */
public class ReactivationService {

    private final ArchiveRepositoryPort archive;

    public ReactivationService(ArchiveRepositoryPort archive) {
        this.archive = archive;
    }

    public List<ArchivedRecord> findInactive(ArchivedResource resource) {
        return archive.findInactive(resource);
    }

    public void activate(ArchivedResource resource, long id) {
        archive.blocker(resource, id).ifPresent(reason -> {
            throw new ConflictException(reason);
        });
        if (!archive.activate(resource, id)) {
            throw new ResourceNotFoundException("No se encontro un registro inactivo con ID: " + id);
        }
    }
}
