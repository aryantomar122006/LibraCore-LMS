package com.library.dao;

import com.library.database.DatabaseManager;
import com.library.model.Member;
import com.library.model.MembershipType;
import com.library.util.LibraryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * SQLite JDBC implementation of {@link MemberDao}.
 */
public class SqliteMemberDao implements MemberDao {

    private final DatabaseManager databaseManager;

    public SqliteMemberDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public Member save(Member member) {
        String sql = """
                INSERT INTO members (member_code, full_name, email, phone, membership_type, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = databaseManager.prepareInsert(conn, sql)) {
            stmt.setString(1, member.getMemberCode());
            stmt.setString(2, member.getFullName());
            stmt.setString(3, member.getEmail());
            stmt.setString(4, member.getPhone());
            stmt.setString(5, member.getMembershipType().name());
            stmt.setString(6, member.getCreatedAt());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    member.setId(keys.getLong(1));
                }
            }
            return member;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to save member: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void update(Member member) {
        String sql = """
                UPDATE members
                SET member_code = ?, full_name = ?, email = ?, phone = ?, membership_type = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, member.getMemberCode());
            stmt.setString(2, member.getFullName());
            stmt.setString(3, member.getEmail());
            stmt.setString(4, member.getPhone());
            stmt.setString(5, member.getMembershipType().name());
            stmt.setLong(6, member.getId());
            int rows = stmt.executeUpdate();
            if (rows == 0) {
                throw new LibraryException("Member not found for update (ID " + member.getId() + ").");
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to update member: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteById(long id) {
        String sql = "DELETE FROM members WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            int rows = stmt.executeUpdate();
            if (rows == 0) {
                throw new LibraryException("Member not found for deletion (ID " + id + ").");
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to delete member: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Member> findById(long id) {
        try (Connection conn = databaseManager.getConnection()) {
            return findById(conn, id);
        } catch (SQLException ex) {
            throw new LibraryException("Failed to find member by ID: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Member> findById(Connection conn, long id) {
        String sql = "SELECT id, member_code, full_name, email, phone, membership_type, created_at FROM members WHERE id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load member: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Member> findByMemberCode(String memberCode) {
        String sql = "SELECT id, member_code, full_name, email, phone, membership_type, created_at FROM members WHERE LOWER(member_code) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, memberCode.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to find member by code: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Member> findByEmail(String email) {
        String sql = "SELECT id, member_code, full_name, email, phone, membership_type, created_at FROM members WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to find member by email: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Member> findAll() {
        String sql = "SELECT id, member_code, full_name, email, phone, membership_type, created_at FROM members ORDER BY id DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            List<Member> members = new ArrayList<>();
            while (rs.next()) {
                members.add(mapRow(rs));
            }
            return members;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load members: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Member> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        String pattern = "%" + keyword.trim().toLowerCase() + "%";
        String sql = """
                SELECT id, member_code, full_name, email, phone, membership_type, created_at
                FROM members
                WHERE LOWER(member_code) LIKE ?
                   OR LOWER(full_name) LIKE ?
                   OR LOWER(email) LIKE ?
                   OR LOWER(phone) LIKE ?
                ORDER BY id DESC
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, pattern);
            stmt.setString(2, pattern);
            stmt.setString(3, pattern);
            stmt.setString(4, pattern);
            try (ResultSet rs = stmt.executeQuery()) {
                List<Member> members = new ArrayList<>();
                while (rs.next()) {
                    members.add(mapRow(rs));
                }
                return members;
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to search members: " + ex.getMessage(), ex);
        }
    }

    private Member mapRow(ResultSet rs) throws SQLException {
        return new Member(
                rs.getLong("id"),
                rs.getString("member_code"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                MembershipType.valueOf(rs.getString("membership_type")),
                rs.getString("created_at")
        );
    }
}
