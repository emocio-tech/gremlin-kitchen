package com.gremlinkitchen.backend.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.model.Profile;
import com.gremlinkitchen.backend.repository.ProfileRepository;

/**
 * Lit et remplace le profil de l'utilisatrice (allergènes). Point d'entrée destiné à être injecté
 * par d'autres fonctionnalités (ex. génération de recettes) : toutes les règles vivent ici.
 */
@Service
public class ProfileService {

    private static final int MAX_ALLERGENS = 20;
    private static final int MAX_ALLERGEN_CODE_POINTS = 50;

    private final ProfileRepository repository;

    ProfileService(ProfileRepository repository) {
        this.repository = repository;
    }

    /**
     * Renvoie le profil mémorisé, ou une liste vide s'il n'y en a pas encore (aucune ligne créée).
     *
     * @throws ProfileUnreadableException si l'accès aux données échoue
     */
    @Transactional(readOnly = true)
    public ProfileDto readProfile() {
        try {
            Optional<Profile> stored = repository.findById(Profile.SINGLE_ID);
            return toDto(stored.map(Profile::getAllergens).orElse(List.of()));
        } catch (DataAccessException exception) {
            throw new ProfileUnreadableException("Le profil est illisible.", exception);
        }
    }

    /**
     * Remplace en bloc la liste d'allergènes : validation du brut, puis nettoyage (vides ignorés),
     * normalisation et fusion des doublons en gardant l'ordre de première apparition.
     *
     * @return le profil tel que mémorisé
     * @throws InvalidProfileException si la demande ne respecte pas le contrat ; le profil reste inchangé
     */
    @Transactional
    public ProfileDto replaceProfile(ProfileDto request) {
        List<String> normalized = normalize(validate(request));
        Profile profile = repository.findById(Profile.SINGLE_ID).orElseGet(Profile::empty);
        profile.replaceAllergens(normalized);
        return toDto(repository.saveAndFlush(profile).getAllergens());
    }

    private static List<String> validate(ProfileDto request) {
        if (request == null || request.allergens() == null) {
            throw new InvalidProfileException("La liste des allergènes est absente.");
        }
        if (request.allergens().size() > MAX_ALLERGENS) {
            throw new InvalidProfileException("Au plus " + MAX_ALLERGENS + " allergènes sont acceptés.");
        }
        List<String> texts = new ArrayList<>();
        for (Object element : request.allergens()) {
            if (!(element instanceof String text)) {
                throw new InvalidProfileException("Chaque allergène doit être un texte.");
            }
            if (text.codePointCount(0, text.length()) > MAX_ALLERGEN_CODE_POINTS) {
                throw new InvalidProfileException(
                        "Un allergène contient au plus " + MAX_ALLERGEN_CODE_POINTS + " caractères.");
            }
            texts.add(text);
        }
        return texts;
    }

    /** Un nom sans aucun caractère alphanumérique (ex. « !! ») ne désigne rien : il est ignoré comme un blanc. */
    private static List<String> normalize(List<String> texts) {
        Set<String> unique = new LinkedHashSet<>();
        for (String text : texts) {
            List<String> tokens = IngredientNameNormalizer.tokens(text);
            if (!tokens.isEmpty()) {
                unique.add(String.join(" ", tokens));
            }
        }
        return List.copyOf(unique);
    }

    private static ProfileDto toDto(List<String> allergens) {
        return new ProfileDto(new ArrayList<Object>(allergens));
    }
}
