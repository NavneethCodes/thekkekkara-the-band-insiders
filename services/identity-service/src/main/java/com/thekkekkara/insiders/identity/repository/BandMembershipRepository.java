package com.thekkekkara.insiders.identity.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.thekkekkara.insiders.identity.entity.BandMembershipEntity;

@Repository
public class BandMembershipRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public BandMembershipRepository(
            NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<BandMembershipEntity> membershipRowMapper = (rs, rowNum) -> new BandMembershipEntity(
            rs.getLong("membership_id"),
            rs.getLong("user_id"),
            rs.getLong("band_id"),
            rs.getLong("role_id"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime());

    public BandMembershipEntity save(BandMembershipEntity entity) {

        String sql = """
                INSERT INTO band_memberships (
                    user_id,
                    band_id,
                    role_id
                )
                VALUES (
                    :userId,
                    :bandId,
                    :roleId
                )
                RETURNING
                    membership_id,
                    user_id,
                    band_id,
                    role_id,
                    created_at,
                    updated_at
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("userId", entity.getUserIdLong())
                .addValue("bandId", entity.getBandIdLong())
                .addValue("roleId", entity.getRoleIdLong());

        return this.jdbcTemplate.queryForObject(
                sql,
                parameters,
                this.membershipRowMapper);
    }

    public Optional<BandMembershipEntity> findByMembershipId(
            Long membershipIdLong) {

        String sql = """
                SELECT
                    membership_id,
                    user_id,
                    band_id,
                    role_id,
                    created_at,
                    updated_at
                FROM band_memberships
                WHERE membership_id = :membershipId
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("membershipId", membershipIdLong);

        List<BandMembershipEntity> results = this.jdbcTemplate.query(
                sql,
                parameters,
                this.membershipRowMapper);

        return results.stream().findFirst();
    }

    public List<BandMembershipEntity> findByUserId(
            Long userIdLong) {

        String sql = """
                SELECT
                    membership_id,
                    user_id,
                    band_id,
                    role_id,
                    created_at,
                    updated_at
                FROM band_memberships
                WHERE user_id = :userId
                ORDER BY membership_id
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("userId", userIdLong);

        return this.jdbcTemplate.query(
                sql,
                parameters,
                this.membershipRowMapper);
    }

    public List<BandMembershipEntity> findByBandId(
            Long bandIdLong) {

        String sql = """
                SELECT
                    membership_id,
                    user_id,
                    band_id,
                    role_id,
                    created_at,
                    updated_at
                FROM band_memberships
                WHERE band_id = :bandId
                ORDER BY membership_id
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("bandId", bandIdLong);

        return this.jdbcTemplate.query(
                sql,
                parameters,
                this.membershipRowMapper);
    }

    public List<BandMembershipEntity> findByUserIdAndBandId(
            Long userIdLong,
            Long bandIdLong) {

        String sql = """
                SELECT
                    membership_id,
                    user_id,
                    band_id,
                    role_id,
                    created_at,
                    updated_at
                FROM band_memberships
                WHERE user_id = :userId
                  AND band_id = :bandId
                ORDER BY membership_id
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("userId", userIdLong)
                .addValue("bandId", bandIdLong);

        return this.jdbcTemplate.query(
                sql,
                parameters,
                this.membershipRowMapper);
    }

    public boolean existsByUserIdAndBandId(
            Long userIdLong,
            Long bandIdLong) {

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM band_memberships m
                    JOIN roles r ON r.role_id = m.role_id
                        AND r.band_id = m.band_id
                    WHERE m.user_id = :userId
                      AND m.band_id = :bandId
                )
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("userId", userIdLong)
                .addValue("bandId", bandIdLong);

        Boolean exists = this.jdbcTemplate.queryForObject(
                sql,
                parameters,
                Boolean.class);

        return Boolean.TRUE.equals(exists);
    }

    public boolean existsByUserIdAndBandIdAndRoleId(
            Long userIdLong,
            Long bandIdLong,
            Long roleIdLong) {

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM band_memberships m
                    JOIN roles r ON r.role_id = m.role_id
                        AND r.band_id = m.band_id
                    WHERE m.user_id = :userId
                      AND m.band_id = :bandId
                      AND m.role_id = :roleId
                )
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("userId", userIdLong)
                .addValue("bandId", bandIdLong)
                .addValue("roleId", roleIdLong);

        Boolean exists = this.jdbcTemplate.queryForObject(
                sql,
                parameters,
                Boolean.class);

        return Boolean.TRUE.equals(exists);
    }

    public boolean deleteByMembershipId(
            Long membershipIdLong) {

        String sql = """
                DELETE FROM band_memberships
                WHERE membership_id = :membershipId
                """;

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("membershipId", membershipIdLong);

        return this.jdbcTemplate.update(sql, parameters) > 0;
    }
}
