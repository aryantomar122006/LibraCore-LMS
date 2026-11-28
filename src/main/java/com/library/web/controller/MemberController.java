package com.library.web.controller;

import com.library.model.Member;
import com.library.model.MembershipType;
import com.library.service.LibraryService;
import com.library.util.LibraryException;
import com.library.web.dto.ApiDtos.MemberRequest;
import com.library.web.dto.ApiDtos.MemberResponse;
import com.library.web.dto.ApiDtos.MessageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for library member CRUD and search operations.
 */
@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final LibraryService libraryService;

    public MemberController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public List<MemberResponse> listMembers(@RequestParam(name = "q", required = false) String query) {
        List<Member> members = (query == null || query.isBlank())
                ? libraryService.getAllMembers()
                : libraryService.searchMembers(query);
        return members.stream()
                .map(m -> MemberResponse.from(m, libraryService.getActiveLoanCountForMember(m.getId())))
                .toList();
    }

    @PostMapping
    public ResponseEntity<MemberResponse> createMember(@RequestBody MemberRequest request) {
        if (request == null) {
            throw new LibraryException("Member payload is required.");
        }
        MembershipType type = parseMembershipType(request);
        Member created = libraryService.registerMember(
                request.memberCode(),
                request.fullName(),
                request.email(),
                request.phone(),
                type
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(MemberResponse.from(created, 0));
    }

    @PutMapping("/{id}")
    public MemberResponse updateMember(@PathVariable("id") long id, @RequestBody MemberRequest request) {
        if (request == null) {
            throw new LibraryException("Member payload is required.");
        }
        MembershipType type = parseMembershipType(request);
        Member updated = libraryService.updateMember(
                id,
                request.memberCode(),
                request.fullName(),
                request.email(),
                request.phone(),
                type
        );
        int active = libraryService.getActiveLoanCountForMember(updated.getId());
        return MemberResponse.from(updated, active);
    }

    @DeleteMapping("/{id}")
    public MessageResponse deleteMember(@PathVariable("id") long id) {
        libraryService.deleteMember(id);
        return new MessageResponse("Member #" + id + " deleted successfully.");
    }

    private MembershipType parseMembershipType(MemberRequest request) {
        try {
            return request.parsedMembershipType();
        } catch (IllegalArgumentException ex) {
            throw new LibraryException("Membership type must be STUDENT or FACULTY.");
        }
    }
}
