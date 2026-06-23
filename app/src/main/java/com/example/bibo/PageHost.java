package com.example.bibo;

/**
 * Navigation contract the host Activity exposes to every fragment.
 *
 * <p>Flow is explicit on purpose: a fragment never pushes the "next" fragment
 * itself, it just asks the host to {@link #goToPage(int)}. This keeps the whole
 * story flow readable in one place (MainActivity) and easy to debug.
 */
public interface PageHost {

    int FIRST_PAGE = 1;
    int LAST_PAGE = 10;

    /** Show story page {@code pageNumber} (1..10). Replaces the current page. */
    void goToPage(int pageNumber);

    /** Pop back to the previous screen. */
    void goBack();
}
