package com.example.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class NewComplaintActivity : AppCompatActivity() {

    private lateinit var textCategory: TextView
    private lateinit var editDescription: EditText
    private lateinit var buttonAddPhoto: Button
    private lateinit var imagePreview: ImageView
    private lateinit var buttonSubmit: Button
    private lateinit var progressBar: ProgressBar

    private var selectedImageUri: Uri? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result: ActivityResult ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            selectedImageUri = data?.data
            if (selectedImageUri != null) {
                imagePreview.visibility = View.VISIBLE
                imagePreview.setImageURI(selectedImageUri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_new_complaint)

        textCategory = findViewById(R.id.textCategory)
        editDescription = findViewById(R.id.editDescription)
        buttonAddPhoto = findViewById(R.id.buttonAddPhoto)
        imagePreview = findViewById(R.id.imagePreview)
        buttonSubmit = findViewById(R.id.buttonSubmit)
        progressBar = findViewById(R.id.progressBar)

        val category = intent.getStringExtra("category") ?: intent.getStringExtra("title")
        textCategory.text = category ?: ""

        buttonAddPhoto.setOnClickListener { openGallery() }
        buttonSubmit.setOnClickListener { handleSubmit(category ?: "") }
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        pickImageLauncher.launch(intent)
    }

    private fun handleSubmit(category: String) {
        val description = editDescription.text?.toString()?.trim().orEmpty()

        if (description.isEmpty()) {
            editDescription.error = "Description is required"
            editDescription.requestFocus()
            return
        }

        setLoading(true)

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            setLoading(false)
            Toast.makeText(this, "Not signed in", Toast.LENGTH_LONG).show()
            return
        }

        val imageUri = selectedImageUri
        if (imageUri != null) {
            uploadImageThenSaveComplaint(user.uid, category, description, imageUri)
        } else {
            saveComplaint(user.uid, category, description, imageUrl = null)
        }
    }

    private fun uploadImageThenSaveComplaint(
        userId: String,
        category: String,
        description: String,
        uri: Uri
    ) {
        val storage = FirebaseStorage.getInstance()
        val fileName = UUID.randomUUID().toString() + ".jpg"
        val ref = storage.reference.child("complaints/$fileName")

        ref.putFile(uri)
            .addOnSuccessListener {
                ref.downloadUrl
                    .addOnSuccessListener { downloadUri ->
                        saveComplaint(userId, category, description, downloadUri.toString())
                    }
                    .addOnFailureListener { e ->
                        setLoading(false)
                        Toast.makeText(this, "Failed to get image URL: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                setLoading(false)
                Toast.makeText(this, "Image upload failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun saveComplaint(
        userId: String,
        category: String,
        description: String,
        imageUrl: String?
    ) {
        val firestore = FirebaseFirestore.getInstance()
        val complaint = hashMapOf(
            "userId" to userId,
            "title" to category,
            "description" to description,
            "category" to category,
            "imageUrl" to imageUrl,
            "status" to "Pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        firestore.collection("issues")
            .add(complaint)
            .addOnSuccessListener {
                setLoading(false)
                Toast.makeText(this, "Complaint submitted!", Toast.LENGTH_LONG).show()
                navigateToTrackComplaints()
            }
            .addOnFailureListener { e ->
                setLoading(false)
                Toast.makeText(this, "Failed to submit: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun setLoading(loading: Boolean) {
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        buttonSubmit.isEnabled = !loading
        buttonAddPhoto.isEnabled = !loading
        editDescription.isEnabled = !loading
    }

    private fun navigateToTrackComplaints() {
        try {
            val intent = Intent(this, TrackComplaintsActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            // If the activity class is not found in this module yet
        }
    }
}

