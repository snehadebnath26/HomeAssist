package com.homeassist.authservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Locale;

@Entity
@Table(
        name = "auth_accounts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_auth_accounts_email",
                        columnNames = "email"
                ),
                @UniqueConstraint(
                        name = "uk_auth_accounts_principal",
                        columnNames = {"principal_type", "principal_id"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class AuthAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Email
    @Column(nullable = false, length = 254)
    private String email;

    @NotBlank
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Role role;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "principal_type", nullable = false, length = 24)
    private PrincipalType principalType;

    @Positive
    @Column(name = "principal_id")
    private Long principalId;

    @Column(nullable = false)
    private boolean enabled = true;

    @NotNull
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @NotNull
    @Column(nullable = false)
    private Instant updatedAt;

    public void setEmail(String email) {
        this.email = normalizeEmail(email);
    }

    @AssertTrue(message = "RESIDENT and TECHNICIAN accounts must be linked to a profile")
    public boolean isPrincipalLinked() {
        return principalType == null
                || principalType == PrincipalType.ADMIN
                || principalId != null;
    }

    @PrePersist
    void prepareForInsert() {
        normalizeEmail();
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void prepareForUpdate() {
        normalizeEmail();
        updatedAt = Instant.now();
    }

    private void normalizeEmail() {
        email = normalizeEmail(email);
    }

    private String normalizeEmail(String value) {
        return value == null ? null : value.trim().toLowerCase(Locale.ROOT);
    }
}
