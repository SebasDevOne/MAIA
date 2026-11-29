package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.ArchivedRecord;
import com.maia.administration.domain.model.ArchivedResource;
import java.util.List;
import java.util.Optional;

public interface ArchiveRepositoryPort {

    List<ArchivedRecord> findInactive(ArchivedResource resource);

    /** Motivo por el que no se puede reactivar (por ejemplo, depende de un registro inactivo). */
    Optional<String> blocker(ArchivedResource resource, long id);

    /** @return false si no habia un registro inactivo con ese id. */
    boolean activate(ArchivedResource resource, long id);
}
