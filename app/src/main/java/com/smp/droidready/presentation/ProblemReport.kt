package com.smp.droidready.presentation

import java.net.URLEncoder

/** What the user says is wrong. [label] goes into the issue, which is written in English. */
enum class ReportReason(val label: String) {
    Wrong("The answer is wrong"),
    Outdated("It's outdated"),
    Unclear("It's unclear or has a typo"),
    Code("The code doesn't compile"),
}

/** Builds a pre-filled GitHub issue on the content repository. */
object ProblemReport {
    const val NEW_ISSUE = "https://github.com/sougandhmp/DroidReady-Content/issues/new"

    /** Keeps the link short enough for browsers and GitHub to accept. */
    const val MAX_DETAILS = 500

    /**
     * Contains what identifies the question and what the user chose or typed: nothing
     * else about the user or their phone.
     */
    fun url(
        questionId: String,
        topicTitle: String,
        question: String,
        reason: ReportReason? = null,
        details: String = "",
    ): String {
        val body = listOfNotNull(
            "**Question:** $question",
            "**Topic:** $topicTitle",
            "**ID:** `$questionId`",
            "",
            "**What is wrong?**",
            reason?.label,
            details.trim().take(MAX_DETAILS).ifEmpty { null },
        ).joinToString("\n", postfix = "\n")
        return "$NEW_ISSUE?title=${encode("Problem with question $questionId")}&body=${encode(body)}"
    }

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
}
