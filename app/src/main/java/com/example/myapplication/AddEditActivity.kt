package com.example.myapplication

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.example.myapplication.models.RestaurantModel
import java.io.File

// Screen for adding a new restaurant or editing an existing one.
class AddEditActivity : AppCompatActivity() {

    private lateinit var inputTitle: TextInputEditText
    private lateinit var inputCuisine: AutoCompleteTextView
    private lateinit var inputDescription: TextInputEditText
    private lateinit var ratingBar: RatingBar
    private lateinit var imagePreview: ImageView
    private lateinit var locationText: TextView

    private var editingId: Long? = null
    private var selectedImageUri: Uri? = null
    private var selectedLat: Double = 52.245954
    private var selectedLng: Double = -7.139539

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit)

        // Toolbar with Back Arrow
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        // Read the id passed from RestaurantListActivity or MainActivity
        val id = intent.getLongExtra("id", -1L)
        editingId = if (id != -1L) id else null

        inputTitle       = findViewById(R.id.inputTitle)
        inputCuisine     = findViewById(R.id.inputCuisine)
        inputDescription = findViewById(R.id.inputDescription)
        ratingBar        = findViewById(R.id.ratingBar)
        imagePreview     = findViewById(R.id.imageViewAdd)
        locationText     = findViewById(R.id.locationText)

        // Populate cuisine dropdown
        val cuisines = resources.getStringArray(R.array.cuisine_types)
        val cuisineAdapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, cuisines)
        inputCuisine.setAdapter(cuisineAdapter)

        // Image Picker Launcher - copies picked image into internal app storage
        val imagePicker =
            registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
                if (uri != null) {
                    val internalUri = saveImageToInternalStorage(uri)
                    if (internalUri != null) {
                        selectedImageUri = internalUri
                        imagePreview.setImageURI(selectedImageUri)
                        Toast.makeText(this, "Photo selected & saved!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Could not save image file", Toast.LENGTH_SHORT).show()
                    }
                }
            }

        // Tapping either the Pick Image button or the Image Frame opens the picker
        findViewById<Button>(R.id.imagePickButton).setOnClickListener {
            imagePicker.launch("image/*")
        }
        imagePreview.setOnClickListener {
            imagePicker.launch("image/*")
        }

        // Map Location Launcher
        val mapPickerLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                selectedLat = data?.getDoubleExtra("latitude", selectedLat) ?: selectedLat
                selectedLng = data?.getDoubleExtra("longitude", selectedLng) ?: selectedLng
                locationText.text = "📍 Location set: %.5f, %.5f".format(selectedLat, selectedLng)
            }
        }

        findViewById<MaterialButton>(R.id.btnPickLocation).setOnClickListener {
            val intent = Intent(this, MapPickerActivity::class.java)
            intent.putExtra("latitude", selectedLat)
            intent.putExtra("longitude", selectedLng)
            mapPickerLauncher.launch(intent)
        }

        // Load existing restaurant data AFTER views and launchers are bound
        if (editingId != null) {
            loadExistingRestaurant(editingId!!)
        }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { saveRestaurant() }
        findViewById<MaterialButton>(R.id.btnCancel).setOnClickListener { finish() }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    // Copies picked content URI into app's private filesDir so it never expires
    private fun saveImageToInternalStorage(uri: Uri): Uri? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val directory = File(filesDir, "restaurant_images").apply { if (!exists()) mkdirs() }
            val file = File(directory, "img_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
            Uri.fromFile(file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Populates form fields with data from an existing restaurant
    private fun loadExistingRestaurant(id: Long) {
        val restaurant = AppData.restaurants.findOne(id)
        if (restaurant == null) {
            Toast.makeText(this, "Restaurant not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        inputTitle.setText(restaurant.title)
        inputCuisine.setText(restaurant.cuisine, false)
        inputDescription.setText(restaurant.description)
        ratingBar.rating = restaurant.rating

        // Restore saved image
        if (!restaurant.imageUri.isNullOrBlank()) {
            selectedImageUri = Uri.parse(restaurant.imageUri)
            try {
                imagePreview.setImageURI(selectedImageUri)
            } catch (_: Exception) {
                imagePreview.setImageResource(android.R.drawable.ic_menu_gallery)
            }
        } else {
            imagePreview.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        // Restore saved location
        selectedLat = restaurant.lat
        selectedLng = restaurant.lng
        locationText.text = "📍 Location set: %.5f, %.5f".format(selectedLat, selectedLng)
    }

    // Builds a RestaurantModel from the form, calls validate(), then saves to JSON.
    private fun saveRestaurant() {
        try {
            val restaurant = RestaurantModel(
                title       = inputTitle.text.toString().trim(),
                cuisine     = inputCuisine.text.toString().trim(),
                description = inputDescription.text.toString().trim(),
                rating      = ratingBar.rating,
                imageUri    = selectedImageUri?.toString(),
                lat         = selectedLat,
                lng         = selectedLng
            )

            if (editingId == null) {
                AppData.restaurants.create(restaurant)
                Toast.makeText(this, "Restaurant added!", Toast.LENGTH_SHORT).show()
            } else {
                restaurant.id = editingId!!
                AppData.restaurants.update(restaurant)
                Toast.makeText(this, "Restaurant updated!", Toast.LENGTH_SHORT).show()
            }

            finish()

        } catch (e: IllegalArgumentException) {
            Toast.makeText(
                this,
                e.message ?: "Please check the entered values.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
