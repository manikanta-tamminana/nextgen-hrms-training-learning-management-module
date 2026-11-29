package com.MyNicProject.hrms.ai.tool;

import java.util.List;

/** The application's own how-to guide. Keep it in step with the real screens. */
public enum HelpTopic {

    CREATE_RECORD("Creating a training record", List.of(
            "Open 'Training records' and choose 'New record'.",
            "Pick the training module and instructor.",
            "Choose 'In progress' if you are still attending, or 'Completed' if you have finished.",
            "For completed training add the certificate number, issue date and a PDF, PNG or JPEG file up to 5 MB.",
            "Select 'Save record'.")),
    COMPLETE_RECORD("Uploading a certificate", List.of(
            "Open the record that is 'In progress' or 'Rejected'.",
            "Choose 'Submit certificate'.",
            "Enter the certificate number and issue date, attach the file and submit.",
            "The record becomes 'Under review' until a reporting officer decides.")),
    REVIEW_RECORD("Reviewing certificates (reporting officers)", List.of(
            "Open 'Review queue' to see records that are under review.",
            "Open a record and download the certificate.",
            "Choose 'Approve', or 'Mark invalid' and explain why.",
            "You cannot review your own record.")),
    STATUSES("Meaning of the statuses", List.of(
            "In progress: training is not finished.",
            "Under review: a certificate was submitted and awaits a reporting officer.",
            "Completed: the certificate was approved.",
            "Rejected: the certificate was marked invalid; submit a corrected one.",
            "Expired: an approved certificate whose expiry date has passed.")),
    ACCOUNTS("Accounts and access", List.of(
            "New employees choose 'Create an account' on the sign-in page.",
            "If your employee ID is already in the directory, ask a reporting officer to set up your sign-in.",
            "A reporting officer approves the registration and assigns a role.",
            "Change your password from your profile page.",
            "If you forget your password, ask a reporting officer to set a new one.")),
    SKILLS("Skills and gap scores", List.of(
            "Open 'My skills' to see required and current levels and to rate yourself.",
            "A self-rating is shown to reporting officers but does not count until a level is verified.",
            "Reporting officers verify levels from an employee's page; approved, unexpired training also counts.",
            "The gap score is the weighted share of requirements not yet met: 0% means all are met.",
            "Coverage is the share of required skills with a verified level or approved training.",
            "Recommendations rank real courses by how much of your gap they close; a roadmap orders them.")),
    CATALOG("Managing modules, types, instructors and departments", List.of(
            "Reporting officers manage these under 'Catalog'.",
            "Items already used in records cannot be deleted; mark modules, types or instructors inactive instead."));

    private final String title;
    private final List<String> steps;

    HelpTopic(String title, List<String> steps) {
        this.title = title;
        this.steps = steps;
    }

    public Article article() {
        return new Article(title, steps);
    }

    public record Article(String title, List<String> steps) {
    }
}
