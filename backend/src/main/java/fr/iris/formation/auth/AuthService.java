package fr.iris.formation.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.EtudiantRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UtilisateurRepository utilisateurs;
    private final EtudiantRepository etudiants;
    private final PasswordEncoder passwords;
    private final String dummyHash;

    public AuthService(UtilisateurRepository utilisateurs, EtudiantRepository etudiants, PasswordEncoder passwords) {
        this.utilisateurs = utilisateurs;
        this.etudiants = etudiants;
        this.passwords = passwords;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    public Utilisateur authenticate(String email, String password) {
        Utilisateur user = utilisateurs.findByEmail(normalizeEmail(email)).orElse(null);
        String hash = user == null ? dummyHash : user.motDePasseHash();
        boolean matches = password.getBytes(StandardCharsets.UTF_8).length <= 72 && passwords.matches(password, hash);
        if (!matches || user == null || user.statut() != StatutCompte.ACTIF) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                    "Identifiants invalides ou compte inactif.");
        }
        return user;
    }

    @Transactional
    public RegisteredStudent register(String nom, String prenom, String email, String password, Niveau niveau) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Mot de passe trop long.");
        }
        ObjectId id = new ObjectId();
        String normalizedEmail = normalizeEmail(email);
        Instant createdAt = Instant.now();
        Utilisateur user = new Utilisateur(id, normalizedEmail, passwords.encode(password),
                Role.ETUDIANT, StatutCompte.ACTIF, createdAt);
        Etudiant etudiant = new Etudiant(id, nom.strip(), prenom.strip(), normalizedEmail, niveau);
        try {
            utilisateurs.insert(user);
            etudiants.insert(etudiant);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT", "Adresse email déjà utilisée.");
        }
        return new RegisteredStudent(etudiant, createdAt);
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public record RegisteredStudent(Etudiant etudiant, Instant dateCreation) {
    }
}
