package com.example.pdf.model;

/** The numbered sections of the report, in order. Every engine uses them for headings, contents and bookmarks. */
public enum Section {
    SUMMARY("summary", "Executive summary"),
    REGIONS("regions", "Sales by region"),
    DETAIL("detail", "Sales detail"),
    MATRIX("matrix", "Product sales by month"),
    NOTES("notes", "Notes and methodology");

    private final String id;
    private final String title;

    Section(String id, String title) {
        this.id = id;
        this.title = title;
    }

    /** Anchor of the section, used by internal links. */
    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    /** The heading as printed: {@code 1. Executive summary}. */
    public String heading() {
        return (ordinal() + 1) + ". " + title;
    }
}
