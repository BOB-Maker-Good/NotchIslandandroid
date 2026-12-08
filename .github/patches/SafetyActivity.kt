package com.notchisland

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** User-triggered safety shortcuts. Location is only shared after the user picks a contact and confirms in their SMS app. */
class SafetyActivity : Activity() {
    private data class Favorite(val name: String, val number: String)
    private var chosen: Favorite? = null
    private val reqContacts = 41
    private val reqLocation = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.getStringExtra("mode")) {
            "fake_call" -> showFakeCall(false)
            else -> beginLocationShare()
        }
    }

    private fun showFakeCall(connected: Boolean) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.rgb(12, 16, 25))
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false) {
            root.addView(TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, 10, 0, 10)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        text(if (connected) "Call in progress" else "Incoming call", 25f, Color.WHITE, true)
        text(if (connected) "Simulated call · no real call is connected" else "Unknown caller", 18f, 0xFFB8C2D1.toInt())
        val action = Button(this).apply {
            isAllCaps = false
            text = if (connected) "End simulation" else "Answer"
            setOnClickListener { if (connected) finish() else showFakeCall(true) }
        }
        root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 24 })
        if (!connected) {
            root.addView(Button(this).apply {
                isAllCaps = false
                text = "Decline"
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })
        }
        setContentView(root)
    }

    private fun beginLocationShare() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), reqContacts)
            return
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), reqLocation)
            return
        }
        chooseFavorite()
    }

    private fun chooseFavorite() {
        val favorites = ArrayList<Favorite>()
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.Contacts.STARRED}=1",
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)?.trim().orEmpty()
                    val number = cursor.getString(1)?.trim().orEmpty()
                    if (name.isNotBlank() && number.isNotBlank() && favorites.none { it.number == number }) {
                        favorites.add(Favorite(name, number))
                    }
                }
            }
        } catch (_: Exception) { }
        if (favorites.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("No starred contacts")
                .setMessage("Star a contact with a phone number in your Contacts app, then try again.")
                .setPositiveButton("OK") { _, _ -> finish() }
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Share your location with")
            .setItems(favorites.map { "${it.name}  ·  ${it.number}" }.toTypedArray()) { _, which ->
                chosen = favorites[which]
                getCurrentLocation()
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .show()
    }

    @Suppress("MissingPermission")
    private fun getCurrentLocation() {
        val manager = getSystemService(LocationManager::class.java)
        val provider = when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> null
        }
        if (provider == null) {
            Toast.makeText(this, "Turn on Location, then try again.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        try {
            manager.getCurrentLocation(provider, null, mainExecutor) { location: Location? ->
                if (location == null) {
                    Toast.makeText(this, "Couldn't get your location. Try again outside or near a window.", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    openMessage(location)
                }
            }
        } catch (_: SecurityException) {
            Toast.makeText(this, "Location permission is needed to share your position.", Toast.LENGTH_LONG).show()
            finish()
        } catch (_: Exception) {
            Toast.makeText(this, "Location is unavailable right now.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun openMessage(location: Location) {
        val contact = chosen ?: run { finish(); return }
        val link = "https://maps.google.com/?q=${location.latitude},${location.longitude}"
        val message = "Here's my current location: $link"
        try {
            val sms = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", contact.number, null))
                .putExtra("sms_body", message)
            startActivity(sms)
        } catch (_: Exception) {
            val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
            startActivity(Intent.createChooser(share, "Share location with ${contact.name}"))
        }
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            beginLocationShare()
        } else {
            Toast.makeText(this, "Permission not granted. You can still call 000 in an emergency.", Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
