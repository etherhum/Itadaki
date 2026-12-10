package fr.epita.gitpushforce.itadaki.controller;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.epita.gitpushforce.itadaki.dto.ProfileDto;
import fr.epita.gitpushforce.itadaki.service.ProfileService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/profile")
@Tag(name = "Profil", description = "Profil et objectifs nutritionnels")
public class ProfileController {

    private final ProfileService service;

    @GetMapping
    @Operation(summary = "Profil et objectifs calculés")
    ProfileDto get() {
        return service.get();
    }

    @PutMapping
    @Operation(summary = "Mettre à jour le profil", description = "Les objectifs (targets) sont recalculés ; le champ est ignoré en entrée.")
    ProfileDto update(@Valid @RequestBody ProfileDto dto) {
        return service.update(dto);
    }
}
