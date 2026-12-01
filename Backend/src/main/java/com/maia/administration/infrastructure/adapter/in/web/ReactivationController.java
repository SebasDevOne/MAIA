package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.service.ReactivationService;
import com.maia.administration.domain.model.ArchivedRecord;
import com.maia.administration.domain.model.ArchivedResource;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registros inactivos y su reactivacion. Solo ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/administration/archived/{resource}")
class ReactivationController {

    private final ReactivationService reactivation;

    ReactivationController(ReactivationService reactivation) {
        this.reactivation = reactivation;
    }

    @GetMapping
    List<ArchivedRecord> inactive(@PathVariable String resource) {
        return reactivation.findInactive(resolve(resource));
    }

    @PutMapping("/{id}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activate(@PathVariable String resource, @PathVariable long id) {
        reactivation.activate(resolve(resource), id);
    }

    private static ArchivedResource resolve(String path) {
        ArchivedResource resource = ArchivedResource.fromPath(path);
        if (resource == null) {
            throw new ResourceNotFoundException("Recurso desconocido: " + path);
        }
        return resource;
    }
}
