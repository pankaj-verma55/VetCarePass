package com.example.vetcare.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

fun openWhatsAppChat(
    context: Context,
    phoneNumber: String,
    message: String = "Hii"
) {
    // Keep only digits (remove +, spaces, dashes)
    var digitsOnly = phoneNumber.replace(Regex("[^0-9]"), "")
    if (digitsOnly.isBlank()) {
        Toast.makeText(context, "Doctor phone number not available", Toast.LENGTH_SHORT).show()
        return
    }
    // Prepend India country code (91) if a 10-digit local mobile number was stored
    if (digitsOnly.length == 10) {
        digitsOnly = "91$digitsOnly"
    }

    val encodedMessage = Uri.encode(message)
    val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digitsOnly&text=$encodedMessage")

    try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            // Fallback to WhatsApp Business or default browser (wa.me)
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp is not installed on this device", Toast.LENGTH_SHORT).show()
        }
    }
}