package com.example.app

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class SignupActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var roomNoInput: EditText
    private lateinit var signUpButton: Button
    private lateinit var loginLink: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        nameInput = findViewById(R.id.etName)
        emailInput = findViewById(R.id.etEmail)
        passwordInput = findViewById(R.id.etPassword)
        roomNoInput = findViewById(R.id.etRoomNo)
        signUpButton = findViewById(R.id.btnSignUp)
        loginLink = findViewById(R.id.tvLoginLink)
        progressBar = findViewById(R.id.progressBar)

        signUpButton.setOnClickListener { onSignUpClicked() }
        loginLink.setOnClickListener { navigateToLogin() }
    }

    private fun onSignUpClicked() {
        val name = nameInput.text?.toString()?.trim().orEmpty()
        val email = emailInput.text?.toString()?.trim().orEmpty()
        val password = passwordInput.text?.toString()?.trim().orEmpty()
        val roomNo = roomNoInput.text?.toString()?.trim().orEmpty()

        if (!validateInputs(name, email, password, roomNo)) return

        setLoading(true)

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    setLoading(false)
                    handleAuthError(task.exception)
                    return@addOnCompleteListener
                }

                val userId = auth.currentUser?.uid
                if (userId.isNullOrEmpty()) {
                    setLoading(false)
                    showToast("Something went wrong. Please try again.")
                    return@addOnCompleteListener
                }

                val userData = hashMapOf(
                    "name" to name,
                    "email" to email,
                    "roomNo" to roomNo,
                    "role" to "student",
                    "createdAt" to FieldValue.serverTimestamp()
                )

                firestore.collection("users").document(userId)
                    .set(userData)
                    .addOnSuccessListener {
                        setLoading(false)
                        showToast("Account created!")
                        navigateToLogin()
                    }
                    .addOnFailureListener { e ->
                        setLoading(false)
                        handleFirestoreError(e)
                    }
            }
    }

    private fun validateInputs(name: String, email: String, password: String, roomNo: String): Boolean {
        if (name.isEmpty()) {
            nameInput.error = "Name is required"
            nameInput.requestFocus()
            return false
        }
        if (email.isEmpty()) {
            emailInput.error = "Email is required"
            emailInput.requestFocus()
            return false
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.error = "Enter a valid email"
            emailInput.requestFocus()
            return false
        }
        if (password.isEmpty()) {
            passwordInput.error = "Password is required"
            passwordInput.requestFocus()
            return false
        }
        if (password.length < 6) {
            passwordInput.error = "Password must be at least 6 characters"
            passwordInput.requestFocus()
            return false
        }
        if (roomNo.isEmpty()) {
            roomNoInput.error = "Room number is required"
            roomNoInput.requestFocus()
            return false
        }
        return true
    }

    private fun handleAuthError(throwable: Throwable?) {
        when (throwable) {
            is FirebaseAuthWeakPasswordException -> showToast("Password is too weak. Use at least 6 characters.")
            is FirebaseAuthUserCollisionException -> showToast("An account with this email already exists.")
            is FirebaseAuthInvalidCredentialsException -> showToast("Invalid email address.")
            is FirebaseNetworkException -> showToast("No internet connection. Please try again.")
            else -> showToast(throwable?.localizedMessage ?: "Signup failed. Please try again.")
        }
    }

    private fun handleFirestoreError(throwable: Throwable?) {
        when (throwable) {
            is FirebaseNetworkException -> showToast("No internet connection. Please try again.")
            else -> showToast(throwable?.localizedMessage ?: "Failed to save user data. Please try again.")
        }
    }

    private fun setLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        nameInput.isEnabled = !isLoading
        emailInput.isEnabled = !isLoading
        passwordInput.isEnabled = !isLoading
        roomNoInput.isEnabled = !isLoading
        signUpButton.isEnabled = !isLoading
        loginLink.isEnabled = !isLoading
    }

    private fun navigateToLogin() {
        // Try common locations for LoginActivity without compile-time dependency.
        val candidateClassNames = listOf(
            "com.example.app.LoginActivity",
            "com.example.app.ui.auth.LoginActivity",
            "com.example.LoginActivity",
            "LoginActivity"
        )
        for (className in candidateClassNames) {
            try {
                val clazz = Class.forName(className)
                val intent = Intent(this, clazz)
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                finish()
                return
            } catch (_: ClassNotFoundException) {
                // Try next candidate
            }
        }
        // Fallback: just finish so user can return to login if activity isn't found
        finish()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}