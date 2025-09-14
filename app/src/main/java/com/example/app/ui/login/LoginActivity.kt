package com.example.app.ui.login

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.app.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var emailEditText: TextInputEditText
    private lateinit var passwordEditText: TextInputEditText
    private lateinit var loginButton: MaterialButton
    private lateinit var progressIndicator: CircularProgressIndicator
    private lateinit var signUpButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        emailLayout = findViewById(R.id.emailLayout)
        passwordLayout = findViewById(R.id.passwordLayout)
        emailEditText = findViewById(R.id.editTextEmail)
        passwordEditText = findViewById(R.id.editTextPassword)
        loginButton = findViewById(R.id.buttonLogin)
        progressIndicator = findViewById(R.id.progressBar)
        signUpButton = findViewById(R.id.buttonSignUp)

        emailEditText.doAfterTextChanged { emailLayout.error = null }
        passwordEditText.doAfterTextChanged { passwordLayout.error = null }

        passwordEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }

        loginButton.setOnClickListener { attemptLogin() }

        signUpButton.setOnClickListener {
            Toast.makeText(this, "Sign up clicked", Toast.LENGTH_SHORT).show()
        }
    }

    private fun attemptLogin() {
        val email: String = emailEditText.text?.toString()?.trim().orEmpty()
        val password: String = passwordEditText.text?.toString()?.trim().orEmpty()

        var isValid = true
        if (email.isEmpty()) {
            emailLayout.error = getString(R.string.mtrl_picker_invalid_format)
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailLayout.error = getString(R.string.mtrl_picker_invalid_format)
            isValid = false
        }

        if (password.isEmpty()) {
            passwordLayout.error = getString(R.string.mtrl_picker_invalid_format)
            isValid = false
        } else if (password.length < 6) {
            passwordLayout.error = getString(R.string.password_too_short_default, 6)
            isValid = false
        }

        if (!isValid) return

        setLoading(true)

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    if (user == null) {
                        setLoading(false)
                        showToast("Authentication failed. Try again.")
                        return@addOnCompleteListener
                    }

                    val uid = user.uid
                    firestore.collection("users").document(uid).get()
                        .addOnSuccessListener { snapshot ->
                            val role = snapshot.getString("role")
                            if (role.isNullOrBlank()) {
                                setLoading(false)
                                showToast("User role not set. Contact support.")
                                return@addOnSuccessListener
                            }
                            navigateToRoleDestination(role)
                        }
                        .addOnFailureListener { ex ->
                            setLoading(false)
                            showToast(mapFirestoreError(ex))
                        }
                } else {
                    setLoading(false)
                    val exception = task.exception
                    showToast(mapAuthError(exception))
                }
            }
    }

    private fun setLoading(isLoading: Boolean) {
        progressIndicator.isVisible = isLoading
        loginButton.isEnabled = !isLoading
        emailEditText.isEnabled = !isLoading
        passwordEditText.isEnabled = !isLoading
    }

    private fun navigateToRoleDestination(role: String) {
        // Use class names as strings to avoid compile-time dependency on dashboard activities
        val targetClassName: String = when (role.lowercase()) {
            "student" -> "com.example.app.ui.student.StudentDashboardActivity"
            "admin" -> "com.example.app.ui.admin.AdminDashboardActivity"
            else -> {
                showToast("Unknown role: $role")
                setLoading(false)
                return
            }
        }

        try {
            val intent = Intent().setClassName(this, targetClassName)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(intent)
            finish()
        } catch (e: ActivityNotFoundException) {
            // If the target Activity doesn't exist yet, inform the user gracefully
            setLoading(false)
            showToast("Destination screen not available.")
        }
    }

    private fun mapAuthError(throwable: Throwable?): String {
        return when (throwable) {
            is FirebaseNetworkException -> "No internet connection."
            is FirebaseAuthException -> when (throwable.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Invalid email address."
                "ERROR_WRONG_PASSWORD" -> "Wrong password."
                "ERROR_USER_NOT_FOUND" -> "No account with this email."
                "ERROR_USER_DISABLED" -> "Account disabled."
                else -> throwable.localizedMessage ?: "Authentication failed."
            }
            else -> throwable?.localizedMessage ?: "Authentication failed."
        }
    }

    private fun mapFirestoreError(throwable: Throwable?): String {
        return when (throwable) {
            is FirebaseNetworkException -> "No internet connection."
            else -> throwable?.localizedMessage ?: "Failed to fetch user role."
        }
    }

    private fun showToast(message: String) {
        if (message.isBlank()) return
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

