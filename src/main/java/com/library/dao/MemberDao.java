package com.library.dao;

import com.library.model.Member;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object contract for Member persistence.
 */
public interface MemberDao {

    Member save(Member member);

    void update(Member member);

    void deleteById(long id);

    Optional<Member> findById(long id);

    Optional<Member> findById(Connection conn, long id);

    Optional<Member> findByMemberCode(String memberCode);

    Optional<Member> findByEmail(String email);

    List<Member> findAll();

    List<Member> search(String keyword);
}
