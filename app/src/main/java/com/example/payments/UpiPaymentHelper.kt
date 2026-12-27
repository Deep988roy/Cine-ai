package com.example.payments

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

object UpiPaymentHelper {
    const val MERCHANT_VPA = "rasmoniroy.8005@okhdfcbank"
    const val MERCHANT_NAME = "CinePulse AI"
    const val SUBSCRIPTION_AMOUNT_INR = "29.00"
    const val TRANSACTION_NOTE = "CinePulse All-Access Pass (Monthly)"

    data class InstalledUpiApp(
        val packageName: String,
        val label: String
    )

    data class UpiParsedResult(
        val status: String, // "SUCCESS", "SUBMITTED", or "FAILED"
        val activatePass: Boolean,
        val note: String
    )

    fun generateTransactionRef(): String {
        val ts = System.currentTimeMillis().toString().takeLast(8)
        val rand = (1000..9999).random()
        return "CP29_${ts}_$rand"
    }

    fun buildUpiPayUri(txRef: String, vpa: String = MERCHANT_VPA): Uri {
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", vpa)
            .appendQueryParameter("pn", MERCHANT_NAME)
            .appendQueryParameter("tr", txRef)
            .appendQueryParameter("tn", TRANSACTION_NOTE)
            .appendQueryParameter("am", SUBSCRIPTION_AMOUNT_INR)
            .appendQueryParameter("cu", "INR")
            .build()
    }

    fun buildUpiIntent(txRef: String, targetPackage: String? = null): Intent {
        return Intent(Intent.ACTION_VIEW, buildUpiPayUri(txRef)).apply {
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
    }

    fun findInstalledUpiApps(context: Context): List<InstalledUpiApp> {
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_VIEW, buildUpiPayUri("PROBE_001"))
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                probeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfos.map { info ->
            InstalledUpiApp(
                packageName = info.activityInfo.packageName,
                label = info.loadLabel(pm).toString()
            )
        }.distinctBy { it.packageName }
    }

    fun parseUpiIntentResult(data: Intent?): UpiParsedResult {
        val rawResponse = data?.getStringExtra("response")
            ?: data?.getStringExtra("Status")
            ?: ""
        if (rawResponse.isBlank()) {
            return UpiParsedResult(
                status = "FAILED",
                activatePass = false,
                note = "UPI app closed without returning a payment response."
            )
        }

        val pairs = rawResponse.split("&").mapNotNull { segment ->
            val idx = segment.indexOf("=")
            if (idx > 0) {
                segment.substring(0, idx).lowercase() to segment.substring(idx + 1)
            } else {
                null
            }
        }.toMap()

        val statusVal = (pairs["status"] ?: rawResponse).trim().uppercase()
        val txnRef = pairs["txnref"] ?: pairs["approvalrefno"] ?: ""
        return when {
            statusVal.contains("SUCCESS") -> UpiParsedResult(
                status = "SUCCESS",
                activatePass = true,
                note = if (txnRef.isNotBlank()) "UPI Approved (Ref: $txnRef)" else "UPI Payment Successful (₹29.00)"
            )
            statusVal.contains("SUBMITTED") || statusVal.contains("PENDING") -> UpiParsedResult(
                status = "SUBMITTED",
                activatePass = true,
                note = "UPI transaction submitted (₹29.00)"
            )
            else -> UpiParsedResult(
                status = "FAILED",
                activatePass = false,
                note = "UPI status: $statusVal"
            )
        }
    }
}
