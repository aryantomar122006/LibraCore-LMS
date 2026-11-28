package com.library.model;

/**
 * Interface representing library items that can be borrowed and returned.
 */
public interface Borrowable {

    boolean isAvailableForLoan();

    void borrowOneCopy();

    void returnOneCopy();
}
