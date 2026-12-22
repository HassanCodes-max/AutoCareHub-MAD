package com.autosync.autocarehub.data.demo

import com.autosync.autocarehub.data.model.ServiceProvider

/**
 * SAMPLE service providers for demonstration. They are fictional: names start with
 * "Demo", phone numbers are placeholders and every description says the record is
 * not a verified business. The admin seeds/removes them from the Admin dashboard.
 */
object DemoProviders {

    private const val NOTE = "Sample record for demonstration only - not a verified business."

    fun list(): List<ServiceProvider> = listOf(
        demo(
            "Demo - City Auto Care Workshop", "Sample address, Blue Area, Islamabad", "+923000000001",
            listOf("Oil Change", "General Inspection", "Engine Service"), 4.6, "Mon-Sat 9:00 AM - 7:00 PM"
        ),
        demo(
            "Demo - Margalla Tyre & Wheel Centre", "Sample address, G-9 Markaz, Islamabad", "+923000000002",
            listOf("Tire Replacement", "Wheel Alignment", "Balancing"), 4.3, "Daily 10:00 AM - 8:00 PM"
        ),
        demo(
            "Demo - Brake & Clutch Specialists", "Sample address, I-10 Industrial Area, Islamabad", "+923000000003",
            listOf("Brake Service", "Repair"), 4.4, "Mon-Sat 9:00 AM - 6:00 PM"
        ),
        demo(
            "Demo - PowerCell Battery Point", "Sample address, Saddar, Rawalpindi", "+923000000004",
            listOf("Battery Replacement", "Electrical"), 4.1, "Mon-Sun 9:00 AM - 9:00 PM", active = false
        ),
        demo(
            "Demo - Capital Car Wash & Detailing", "Sample address, F-7 Markaz, Islamabad", "+923000000005",
            listOf("Washing", "Detailing", "General Inspection"), 4.0, "Daily 8:00 AM - 10:00 PM"
        )
    )

    private fun demo(
        name: String, address: String, phone: String, services: List<String>,
        rating: Double, hours: String, active: Boolean = true
    ) = ServiceProvider(
        name = name,
        address = address,
        phone = phone,
        services = services,
        description = "$NOTE Offers: ${services.joinToString()}.",
        rating = rating,
        openingHours = hours,
        isActive = active,
        isDemo = true
    )
}
