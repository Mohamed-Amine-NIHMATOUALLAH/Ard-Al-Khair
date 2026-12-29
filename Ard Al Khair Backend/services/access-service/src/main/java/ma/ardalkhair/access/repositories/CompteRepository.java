package ma.ardalkhair.access.repositories;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import ma.ardalkhair.access.entities.CompteEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CompteRepository extends JpaRepository<CompteEntity, UUID> {
    Optional<CompteEntity> findByIssuerAndKeycloakId(String issuer, String keycloakId);

    @Modifying(clearAutomatically = true)
    @Query(value = """
            with nouveau as (
                insert into access_account (id, issuer, keycloak_id, role, statut, created_at, updated_at, version, nom, prenom)
                values (:id, :issuer, :subject, :role, 'EN_ATTENTE', :maintenant, :maintenant, 0, :nom, :prenom)
                on conflict (issuer, keycloak_id) do nothing
                returning id
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select id, id, 'CREATE_ACCOUNT', :maintenant, 'SUCCESS', :correlation from nouveau
            """, nativeQuery = true)
    int createAdministrativeAccount(UUID id, String issuer, String subject, String role, String nom, String prenom, Instant maintenant, UUID correlation);

    @Modifying(clearAutomatically = true)
    @Query(value = """
            with modification as (
                update access_account set statut = :statut, version = version + 1,
                       updated_at = greatest(updated_at, :maintenant)
                 where id = :id and statut <> :statut
                returning id
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select acteur.id, modification.id, 'CHANGE_STATUS', :maintenant, 'SUCCESS', :correlation
              from modification cross join access_account acteur
             where acteur.issuer = :acteurIssuer and acteur.keycloak_id = :acteurSubject
            """, nativeQuery = true)
    int updateAdministrativeStatus(UUID id, String statut, Instant maintenant, String acteurIssuer, String acteurSubject, UUID correlation);

    @Modifying(clearAutomatically = true)
    @Query(value = """
            with modification as (
                update access_account set role = :role, version = version + 1,
                       updated_at = greatest(updated_at, :maintenant)
                 where id = :id and role <> :role
                returning id
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select acteur.id, modification.id, 'CHANGE_ROLE', :maintenant, 'SUCCESS', :correlation
              from modification cross join access_account acteur
             where acteur.issuer = :acteurIssuer and acteur.keycloak_id = :acteurSubject
            """, nativeQuery = true)
    int updateAdministrativeRole(UUID id, String role, Instant maintenant, String acteurIssuer, String acteurSubject, UUID correlation);

    @Query("""
            select c from CompteEntity c
            where (:statut is null or c.statut = :statut)
              and (:role is null or c.role = :role)
              and (:recherche = '' or locate(lower(:recherche),
                  lower(concat(concat(coalesce(c.nom, ''), ' '), coalesce(c.prenom, '')))) > 0)
            """)
    Page<CompteEntity> rechercherAdministration(StatutCompte statut, Role role, String recherche, Pageable pagination);

    @Modifying
    @Query(value = """
            with actif as (
                select id from access_account
                where issuer = :issuer and keycloak_id = :subject and statut = 'ACTIF'
                for update
            ), purge as (
                delete from access_email_change_intent i using actif
                where i.account_id = actif.id and i.expires_at < :maintenant
            ), intention as (
                insert into access_email_change_intent (correlation_id, account_id, previous_email, expires_at)
                select :correlationId, id, :emailActuel, cast(:expiration as timestamptz) from actif
                returning account_id
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select account_id, account_id, 'REQUEST_EMAIL_CHANGE', :maintenant, 'PREPARED', :correlationId
            from intention
            """, nativeQuery = true)
    int auditDemandeEmailActif(String issuer, String subject, Instant maintenant, Instant expiration,
                                UUID correlationId, String emailActuel);

    @Modifying(clearAutomatically = true)
    @Query(value = """
            with confirmation as (
                update access_account c set verified_email = :email, verified_email_issued_at = :emission,
                    version = c.version + 1, updated_at = greatest(c.updated_at, :maintenant)
                where c.issuer = :issuer and c.keycloak_id = :subject and c.statut = 'ACTIF'
                    and c.version = :version
                    and (c.verified_email_issued_at is null or c.verified_email_issued_at < :emission)
                    and exists (
                        select 1 from access_email_change_intent i
                        where i.account_id = c.id and i.correlation_id = :correlation
                            and i.expires_at > :maintenant
                            and i.expires_at - interval '30 minutes' <= cast(:emission as timestamptz)
                            and lower(i.previous_email) <> lower(cast(:email as varchar)))
                    and not exists (
                        select 1 from access_account_audit a
                        where a.account_id = c.id and a.correlation_id = :correlation
                            and a.action = 'CONFIRM_EMAIL_CHANGE')
                returning c.id
            ), consommation as (
                delete from access_email_change_intent i using confirmation
                where i.correlation_id = :correlation and i.account_id = confirmation.id
                returning i.account_id
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select account_id, account_id, 'CONFIRM_EMAIL_CHANGE', :maintenant, 'SUCCESS', :correlation from consommation
            """, nativeQuery = true)
    void confirmOwnEmail(String issuer, String subject, UUID correlation, long version,
                         String email, Instant emission, Instant maintenant);

    @Query(value = """
            select exists (
                select 1 from access_account_audit where account_id = :compte
                    and correlation_id = :correlation and action = 'CONFIRM_EMAIL_CHANGE')
            """, nativeQuery = true)
    boolean emailConfirmationRecorded(UUID compte, UUID correlation);

    @Modifying
    @Query(value = """
            with nouveau as (
                insert into access_account
                    (id, issuer, keycloak_id, role, statut, created_at, updated_at, version, nom, prenom, telephone)
                values (:id, :issuer, :subject, :role, :statut, :createdAt, :updatedAt, 0, :nom, :prenom, :telephone)
                on conflict (issuer, keycloak_id) do nothing
                returning id, created_at
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select id, id, 'REGISTER_FARMER', created_at, 'SUCCESS', id from nouveau
            """, nativeQuery = true)
    void insertIfAbsent(UUID id, String issuer, String subject, String role, String statut,
                        Instant createdAt, Instant updatedAt, String nom, String prenom, String telephone);

    @Modifying(clearAutomatically = true)
    @Query(value = """
            with activation as (
                update access_account
                   set statut = 'ACTIF', version = version + 1, updated_at = greatest(updated_at, :maintenant)
                 where issuer = :issuer and keycloak_id = :subject
                   and role = 'AGRICULTEUR' and statut = 'EN_ATTENTE'
                 returning id, updated_at
            )
            insert into access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
            select id, id, 'ACTIVATE_VERIFIED_FARMER', updated_at, 'SUCCESS', :correlationId from activation
            """, nativeQuery = true)
    void activatePendingFarmer(String issuer, String subject, Instant maintenant, UUID correlationId);

    @Modifying(clearAutomatically = true)
    @Query(value = """
            update access_account
               set nom = coalesce(cast(:nom as varchar), nom),
                   prenom = coalesce(cast(:prenom as varchar), prenom),
                   telephone = coalesce(cast(:telephone as varchar), telephone),
                   version = version + 1,
                   updated_at = greatest(updated_at, :maintenant)
             where issuer = :issuer and keycloak_id = :subject and statut = 'ACTIF' and version = :version
            """, nativeQuery = true)
    int updateOwnActiveProfile(String issuer, String subject, String nom, String prenom, String telephone,
                               long version, Instant maintenant);
}
