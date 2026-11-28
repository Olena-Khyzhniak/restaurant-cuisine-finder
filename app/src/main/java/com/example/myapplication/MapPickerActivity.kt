package com.example.myapplication

import android.app.Activity
import android.location.Geocoder
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Locale

// Full-screen OSM map that lets the user search by Town/Eircode or tap to pick a location.
class MapPickerActivity : AppCompatActivity() {

    private lateinit var map: MapView
    private lateinit var searchInput: TextInputEditText
    private var selectedPoint: GeoPoint? = null
    private var marker: Marker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure osmdroid tile cache and user agent to avoid 403 errors
        val config = org.osmdroid.config.Configuration.getInstance()
        config.load(this, androidx.preference.PreferenceManager.getDefaultSharedPreferences(this))
        config.userAgentValue = "$packageName/1.0 (Android; osmdroid)"

        setContentView(R.layout.activity_map_picker)

        // Show Up/Back arrow in the toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)
        toolbar.setNavigationOnClickListener {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }

        // Use DEFAULT_TILE_SOURCE — more reliable than MAPNIK on emulators
        map = findViewById(R.id.map)
        map.setTileSource(TileSourceFactory.DEFAULT_TILE_SOURCE)
        map.setMultiTouchControls(true)
        map.setUseDataConnection(true)

        // Setup Town / Eircode / Address search input
        searchInput = findViewById(R.id.inputSearchLocation)
        val searchButton = findViewById<MaterialButton>(R.id.btnSearchLocation)

        searchButton.setOnClickListener { performLocationSearch() }
        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performLocationSearch()
                true
            } else {
                false
            }
        }

        // Use the coordinates passed from AddEditActivity, or default to Waterford
        val lat = intent.getDoubleExtra("latitude", 52.245954)
        val lon = intent.getDoubleExtra("longitude", -7.139539)
        val start = GeoPoint(lat, lon)

        map.controller.setZoom(17.0)
        map.controller.setCenter(start)

        // Place a marker at the starting location immediately
        setSelectedPoint(start)

        // Show all existing restaurants as markers on the map
        showExistingRestaurants()

        // Listen for single tap and long press to move the selected marker
        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(point: GeoPoint): Boolean {
                setSelectedPoint(point)
                return true
            }

            override fun longPressHelper(point: GeoPoint): Boolean {
                setSelectedPoint(point)
                return true
            }
        }
        map.overlays.add(MapEventsOverlay(receiver))

        // Cancel returns to AddEditActivity without changing the location
        findViewById<Button>(R.id.cancelLocationButton).setOnClickListener {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }

        // Confirm returns the selected coordinates to AddEditActivity
        findViewById<Button>(R.id.confirmLocationButton).setOnClickListener {
            val point = selectedPoint ?: return@setOnClickListener
            val result = intent
                .putExtra("latitude", point.latitude)
                .putExtra("longitude", point.longitude)
            setResult(Activity.RESULT_OK, result)
            finish()
        }
    }

    // Geocodes the user's Town / Eircode / Address query and moves the map pin
    private fun performLocationSearch() {
        val query = searchInput.text.toString().trim()
        if (query.isEmpty()) {
            Toast.makeText(this, "Please enter a town, address or Eircode", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocationName(query, 1)

            if (!results.isNullOrEmpty()) {
                val found = results[0]
                val point = GeoPoint(found.latitude, found.longitude)
                map.controller.setZoom(17.0)
                map.controller.animateTo(point)
                setSelectedPoint(point)

                val placeName = found.locality ?: found.featureName ?: query
                Toast.makeText(this, "Found: $placeName", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Location not found for '$query'", Toast.LENGTH_LONG).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Could not search location. Please check connection.", Toast.LENGTH_LONG).show()
        }
    }

    // Up arrow behaves the same as Cancel
    override fun onSupportNavigateUp(): Boolean {
        setResult(Activity.RESULT_CANCELED)
        finish()
        return true
    }

    // Places or moves the selection marker
    private fun setSelectedPoint(point: GeoPoint) {
        selectedPoint = point

        if (marker == null) {
            marker = Marker(map).apply {
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(marker)
        }

        marker?.position = point
        marker?.title = "Selected location"
        map.invalidate()
    }

    // Adds a read-only marker for every saved restaurant so the user can see existing locations
    private fun showExistingRestaurants() {
        AppData.restaurants.findAll().forEach { restaurant ->
            val point = GeoPoint(restaurant.lat, restaurant.lng)
            val existingMarker = Marker(map).apply {
                position = point
                title    = restaurant.title
                snippet  = restaurant.cuisine
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(existingMarker)
        }
        map.invalidate()
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
    }

    override fun onPause() {
        map.onPause()
        super.onPause()
    }
}
