package com.footballiq.kids.domain.model

/**
 * Player profile (PRD section 4.1). Minimum personal data: no real name,
 * no full birth date - only age group and training context.
 */

enum class Environment(val id: String, val labelFa: String) {
    HOME("HOME", "خانه"),
    FIELD("FIELD", "فضای باز / زمین");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: HOME
    }
}

enum class Experience(val id: String, val labelFa: String) {
    ZERO("ZERO", "بدون تجربه (از صفر)"),
    SOME("SOME", "کمی آشنایی دارم");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: ZERO
    }
}

enum class Equipment(val id: String, val labelFa: String) {
    BALL("BALL", "توپ فوتبال"),
    CONES("CONES", "مخروط یا بطری"),
    WALL("WALL", "دیوار / سطح پاس"),
    GOAL("GOAL", "دروازه کوچک"),
    MARKERS("MARKERS", "علامت‌گذار (سنگ، نوار)");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id }
    }
}

data class PlayerProfile(
    val ageGroup: String = "10-12",
    val ageYears: Int? = null,
    val experience: Experience = Experience.ZERO,
    val goal: String = "یادگیری اصول و مهارت‌های پایه",
    /**
     * Audit fix (P0): a child may train BOTH at home and on a football field,
     * so the profile carries a non-empty SET of environments instead of a single
     * choice. Sessions pick one concrete context when several are available.
     */
    val environments: Set<Environment> = setOf(Environment.HOME),
    val equipment: Set<Equipment> = setOf(Equipment.BALL),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    /** Environment used when no explicit session context is chosen. */
    val defaultEnvironment: Environment
        get() = environments.firstOrNull() ?: Environment.HOME

    val environmentsLabelFa: String
        get() = environments.sortedBy { it.ordinal }.joinToString(" + ") { it.labelFa }
}
