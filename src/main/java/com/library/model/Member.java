package com.library.model;

import com.library.util.LibraryException;
import com.library.util.ValidationUtil;

/**
 * Represents a registered library member (Student or Faculty).
 */
public class Member extends BaseEntity {

    private String memberCode;
    private String fullName;
    private String email;
    private String phone;
    private MembershipType membershipType;

    public Member(String memberCode,
                  String fullName,
                  String email,
                  String phone,
                  MembershipType membershipType) {
        this(0L, memberCode, fullName, email, phone, membershipType, null);
    }

    public Member(long id,
                  String memberCode,
                  String fullName,
                  String email,
                  String phone,
                  MembershipType membershipType,
                  String createdAt) {
        super(id, createdAt);
        setMemberCode(memberCode);
        setFullName(fullName);
        setEmail(email);
        setPhone(phone);
        setMembershipType(membershipType);
    }

    public String getMemberCode() {
        return memberCode;
    }

    public void setMemberCode(String memberCode) {
        this.memberCode = ValidationUtil.requireNonBlank(memberCode, "Member code").toUpperCase();
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = ValidationUtil.requireNonBlank(fullName, "Full name");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = ValidationUtil.requireValidEmail(email);
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = ValidationUtil.requireValidPhone(phone);
    }

    public MembershipType getMembershipType() {
        return membershipType;
    }

    public void setMembershipType(MembershipType membershipType) {
        if (membershipType == null) {
            throw new LibraryException("Membership type must be selected.");
        }
        this.membershipType = membershipType;
    }

    public int getMaxBorrowLimit() {
        return membershipType.getMaxBooksAllowed();
    }

    public int getLoanDurationDays() {
        return membershipType.getLoanDurationDays();
    }

    public double calculateFine(long overdueDays) {
        return membershipType.calculateFine(overdueDays);
    }

    @Override
    public String getDisplaySummary() {
        return fullName + " (" + memberCode + " - " + membershipType.getDisplayName() + ")";
    }

    @Override
    public String toString() {
        return memberCode + " - " + fullName + " [" + membershipType.getDisplayName() + "]";
    }
}
