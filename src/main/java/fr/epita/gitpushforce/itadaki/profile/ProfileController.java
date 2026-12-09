package fr.epita.gitpushforce.itadaki.profile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/profile")
@Tag(name = "Profil", description = "Profil et objectifs nutritionnels")
class ProfileController {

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
