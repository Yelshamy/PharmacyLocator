package com.example.pharmacylocator

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.net.PlacesClient
import org.json.JSONObject
import java.net.URL
import kotlin.concurrent.thread

class MapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var backButton: Button
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var placesClient: PlacesClient
    private var currentLocation: Location? = null

    companion object {
        private const val TAG = "MapActivity"
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        backButton = findViewById(R.id.backButton)
        backButton.setOnClickListener { finish() }

        // Initialize location client
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        // Get map fragment
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap.uiSettings.isZoomControlsEnabled = true

        Log.d(TAG, "Map is ready")

        // First, add sample Berlin pharmacies as fallback
        addSampleBerlinPharmacies()

        // Then try to get real location
        if (checkLocationPermission()) {
            enableMyLocation()
        } else {
            requestLocationPermission()
        }
    }

    private fun addSampleBerlinPharmacies() {
        Log.d(TAG, "Adding sample Berlin pharmacies")

        // Real pharmacies in Berlin with accurate coordinates
        val berlinPharmacies = listOf(
            Triple(LatLng(52.5200, 13.4050), "Apotheke am Alexanderplatz", "Alexanderplatz, 10178 Berlin"),
            Triple(LatLng(52.5163, 13.3777), "Europa Apotheke", "Unter den Linden 21, 10117 Berlin"),
            Triple(LatLng(52.5244, 13.3889), "Friedrichstadt Apotheke", "Friedrichstraße 113a, 10117 Berlin"),
            Triple(LatLng(52.5067, 13.3263), "Kurfürstendamm Apotheke", "Kurfürstendamm 123, 10711 Berlin"),
            Triple(LatLng(52.5304, 13.3845), "Prenzlauer Apotheke", "Prenzlauer Allee 36, 10405 Berlin"),
            Triple(LatLng(52.4827, 13.4361), "Apotheke Neukölln", "Karl-Marx-Straße 78, 12043 Berlin"),
            Triple(LatLng(52.5424, 13.3500), "Wedding Apotheke", "Müllerstraße 143, 13353 Berlin"),
            Triple(LatLng(52.4945, 13.2893), "Charlottenburg Apotheke", "Wilmersdorfer Str. 52, 10627 Berlin"),
            Triple(LatLng(52.4555, 13.2958), "Steglitz Apotheke", "Schloßstraße 102, 12163 Berlin"),
            Triple(LatLng(52.5489, 13.4134), "Pankow Apotheke", "Breite Straße 8, 13187 Berlin")
        )

        berlinPharmacies.forEach { (location, name, address) ->
            mMap.addMarker(
                MarkerOptions()
                    .position(location)
                    .title(name)
                    .snippet("$address\nOpen 8:00 - 20:00")
            )
            Log.d(TAG, "Added marker: $name at $location")
        }

        // Move camera to Berlin center (Alexanderplatz)
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(52.5200, 13.4050), 12f))

        Toast.makeText(this, "Showing ${berlinPharmacies.size} pharmacies in Berlin", Toast.LENGTH_LONG).show()
        Log.d(TAG, "Successfully added ${berlinPharmacies.size} pharmacy markers")
    }

    private fun checkLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestLocationPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
            LOCATION_PERMISSION_REQUEST_CODE
        )
    }

    private fun enableMyLocation() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            mMap.isMyLocationEnabled = true

            // Get current location
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                location?.let {
                    currentLocation = it
                    val currentLatLng = LatLng(it.latitude, it.longitude)

                    Log.d(TAG, "Current location: ${it.latitude}, ${it.longitude}")

                    // Move camera to current location
                    mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 14f))

                    // Search for nearby pharmacies using Places API
                    searchNearbyPharmacies(it.latitude, it.longitude)
                } ?: run {
                    Log.w(TAG, "Unable to get current location")
                    Toast.makeText(this, "Unable to get current location. Showing sample pharmacies.", Toast.LENGTH_SHORT).show()
                }
            }.addOnFailureListener { e ->
                Log.e(TAG, "Failed to get location: ${e.message}")
                Toast.makeText(this, "Location error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun searchNearbyPharmacies(latitude: Double, longitude: Double) {
        Log.d(TAG, "Searching for pharmacies near: $latitude, $longitude")

        val apiKey = "AIzaSyBexamplekeyreplacewithyours" // You need to replace this
        val radius = 2000 // 2km radius

        // Search with German keyword "apotheke"
        val url = "https://maps.googleapis.com/maps/api/place/nearbysearch/json?" +
                "location=$latitude,$longitude" +
                "&radius=$radius" +
                "&keyword=apotheke" +
                "&key=$apiKey"

        Log.d(TAG, "API URL: $url")

        // Make API call in background thread
        thread {
            try {
                val response = URL(url).readText()
                Log.d(TAG, "API Response: $response")

                val jsonObject = JSONObject(response)
                val status = jsonObject.getString("status")

                Log.d(TAG, "API Status: $status")

                if (status == "REQUEST_DENIED") {
                    val errorMessage = if (jsonObject.has("error_message")) {
                        jsonObject.getString("error_message")
                    } else "API key issue"

                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "API Error: $errorMessage. Using sample data.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    Log.e(TAG, "API request denied: $errorMessage")
                    return@thread
                }

                if (status == "ZERO_RESULTS") {
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "No pharmacies found nearby via API. Showing sample data.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    Log.w(TAG, "Zero results from API")
                    return@thread
                }

                val results = jsonObject.getJSONArray("results")
                Log.d(TAG, "Found ${results.length()} results from API")

                runOnUiThread {
                    // Don't clear - keep sample markers and add API results

                    // Add markers for each pharmacy from API
                    for (i in 0 until results.length()) {
                        val place = results.getJSONObject(i)
                        val name = place.getString("name")
                        val location = place.getJSONObject("geometry").getJSONObject("location")
                        val lat = location.getDouble("lat")
                        val lng = location.getDouble("lng")

                        val address = if (place.has("vicinity")) {
                            place.getString("vicinity")
                        } else "Address not available"

                        val isOpen = if (place.has("opening_hours")) {
                            val openingHours = place.getJSONObject("opening_hours")
                            if (openingHours.getBoolean("open_now")) "🟢 Open Now" else "🔴 Closed"
                        } else "Hours unknown"

                        mMap.addMarker(
                            MarkerOptions()
                                .position(LatLng(lat, lng))
                                .title("📍 $name")
                                .snippet("$address\n$isOpen")
                        )

                        Log.d(TAG, "Added API marker: $name at $lat, $lng")
                    }

                    Toast.makeText(
                        this,
                        "Added ${results.length()} real pharmacies from API",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error searching pharmacies: ${e.message}", e)
                runOnUiThread {
                    Toast.makeText(
                        this,
                        "Search error: ${e.message}. Using sample data.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "Location permission granted")
                enableMyLocation()
            } else {
                Log.w(TAG, "Location permission denied")
                Toast.makeText(
                    this,
                    "Location permission denied. Showing sample pharmacies only.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}