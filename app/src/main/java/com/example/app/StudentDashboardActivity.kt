package com.example.app

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class StudentDashboardActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_dashboard)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val welcomeTextView: TextView = findViewById(R.id.tvWelcome)
        setWelcomeName(welcomeTextView)

        val cardIdToCategory: Map<Int, String> = mapOf(
            R.id.cardMessFoodQuality to "Mess Food Quality",
            R.id.cardElectricalIssues to "Electrical Issues",
            R.id.cardWaterSupply to "Water Supply",
            R.id.cardWifiInternet to "WiFi/Internet",
            R.id.cardCleanlinessMaintenance to "Cleanliness & Maintenance"
        )

        cardIdToCategory.forEach { (cardId, category) ->
            val cardView: MaterialCardView = findViewById(cardId)
            cardView.setOnClickListener { openNewComplaint(category) }
        }

        val fab: FloatingActionButton = findViewById(R.id.fabNewComplaint)
        fab.setOnClickListener { openNewComplaint("General") }
    }

    private fun openNewComplaint(category: String) {
        val intent = Intent(this, NewComplaintActivity::class.java)
        intent.putExtra("category", category)
        startActivity(intent)
    }

    private fun setWelcomeName(welcomeTextView: TextView) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            welcomeTextView.text = "Hi, there!"
            return
        }

        val uid: String = currentUser.uid
        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { documentSnapshot ->
                val name: String = documentSnapshot.getString("name")?.takeIf { it.isNotBlank() } ?: "there"
                welcomeTextView.text = "Hi, $name!"
            }
            .addOnFailureListener {
                welcomeTextView.text = "Hi, there!"
            }
    }
}

