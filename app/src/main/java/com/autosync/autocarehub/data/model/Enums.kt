package com.autosync.autocarehub.data.model

import java.util.Calendar
import java.util.Date

/*
 * Enum classes for every fixed list of choices in the app.
 * Firestore stores the human-readable `label` (or `value`) as a String,
 * and the enums convert between the stored text and type-safe Kotlin values.
 */

enum class UserRole(val value: String) {
    USER("user"),
    ADMIN("admin");

    companion object {
        fun from(value: String?): UserRole = entries.firstOrNull { it.value == value } ?: USER
    }
}

enum class VehicleType(val label: String) {
    CAR("Car"), SUV("SUV"), MOTORCYCLE("Motorcycle"), VAN("Van"), PICKUP("Pickup"), TRUCK("Truck"), OTHER("Other");

    companion object {
        val labels = entries.map { it.label }
    }
}

enum class FuelType(val label: String) {
    PETROL("Petrol"), DIESEL("Diesel"), CNG("CNG"), HYBRID("Hybrid"), ELECTRIC("Electric");

    companion object {
        val labels = entries.map { it.label }
    }
}

enum class Transmission(val label: String) {
    MANUAL("Manual"), AUTOMATIC("Automatic");

    companion object {
        val labels = entries.map { it.label }
    }
}

enum class VehicleStatus(val label: String) {
    ACTIVE("Active"), IN_SERVICE("In Service"), INACTIVE("Inactive");

    companion object {
        val labels = entries.map { it.label }
        fun from(label: String?): VehicleStatus = entries.firstOrNull { it.label == label } ?: ACTIVE
    }
}

enum class ServiceCategory(val label: String) {
    OIL_CHANGE("Oil Change"),
    TIRE_REPLACEMENT("Tire Replacement"),
    BRAKE_SERVICE("Brake Service"),
    ENGINE_SERVICE("Engine Service"),
    BATTERY_REPLACEMENT("Battery Replacement"),
    GENERAL_INSPECTION("General Inspection"),
    REPAIR("Repair"),
    OTHER("Other");

    companion object {
        val labels = entries.map { it.label }
    }
}

enum class ExpenseCategory(val label: String) {
    MAINTENANCE("Maintenance"), REPAIR("Repair"), FUEL("Fuel"), PARTS("Parts"), INSURANCE("Insurance"), OTHER("Other");

    companion object {
        val labels = entries.map { it.label }
        fun from(label: String?): ExpenseCategory = entries.firstOrNull { it.label == label } ?: OTHER
    }
}

enum class ReminderCategory(val label: String) {
    OIL_CHANGE("Oil Change"),
    TIRE_INSPECTION("Tire Inspection"),
    BRAKE_INSPECTION("Brake Inspection"),
    GENERAL_SERVICE("General Service"),
    REGISTRATION_RENEWAL("Registration Renewal"),
    INSURANCE_RENEWAL("Insurance Renewal"),
    OTHER("Other");

    companion object {
        val labels = entries.map { it.label }
    }
}

/**
 * Reminder status. Only COMPLETED is chosen by the user; the other three are
 * calculated from the due date every time the reminder is shown or saved.
 */
enum class ReminderStatus(val value: String) {
    UPCOMING("upcoming"), DUE("due"), OVERDUE("overdue"), COMPLETED("completed");

    companion object {
        /** A reminder becomes "due" this many days before its due date. */
        const val DUE_SOON_DAYS = 7

        fun from(value: String?): ReminderStatus = entries.firstOrNull { it.value == value } ?: UPCOMING

        fun evaluate(completed: Boolean, dueDate: Date?, today: Date = Date()): ReminderStatus {
            if (completed) return COMPLETED
            if (dueDate == null) return UPCOMING
            val startOfToday = startOfDay(today)
            val dueSoonLimit = Calendar.getInstance().apply {
                time = startOfToday
                add(Calendar.DAY_OF_YEAR, DUE_SOON_DAYS)
            }.time
            return when {
                dueDate.before(startOfToday) -> OVERDUE
                !dueDate.after(dueSoonLimit) -> DUE
                else -> UPCOMING
            }
        }

        private fun startOfDay(date: Date): Date = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
    }
}
