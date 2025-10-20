package com.example.pharmacylocator

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class ProfileActivity : AppCompatActivity() {

    private lateinit var nameTextView: TextView
    private lateinit var emailTextView: TextView
    private lateinit var phoneEditText: EditText
    private lateinit var addressEditText: EditText
    private lateinit var updateButton: Button
    private lateinit var backButton: Button
    private lateinit var mAuth: FirebaseAuth
    private lateinit var mDatabase: DatabaseReference
    private lateinit var userId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        mAuth = FirebaseAuth.getInstance()
        userId = mAuth.currentUser?.uid ?: ""
        mDatabase = FirebaseDatabase.getInstance().getReference("Users").child(userId)

        nameTextView = findViewById(R.id.nameTextView)
        emailTextView = findViewById(R.id.emailTextView)
        phoneEditText = findViewById(R.id.phoneEditText)
        addressEditText = findViewById(R.id.addressEditText)
        updateButton = findViewById(R.id.updateButton)
        backButton = findViewById(R.id.backButton)

        loadUserData()

        updateButton.setOnClickListener { updateProfile() }
        backButton.setOnClickListener { finish() }
    }

    private fun loadUserData() {
        mDatabase.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(dataSnapshot: DataSnapshot) {
                if (dataSnapshot.exists()) {
                    val name = dataSnapshot.child("name").getValue(String::class.java)
                    val email = dataSnapshot.child("email").getValue(String::class.java)
                    val phone = dataSnapshot.child("phone").getValue(String::class.java)
                    val address = dataSnapshot.child("address").getValue(String::class.java)

                    nameTextView.text = "Name: ${name ?: "N/A"}"
                    emailTextView.text = "Email: ${email ?: "N/A"}"
                    phone?.let { phoneEditText.setText(it) }
                    address?.let { addressEditText.setText(it) }
                }
            }

            override fun onCancelled(databaseError: DatabaseError) {
                Toast.makeText(this@ProfileActivity, "Failed to load data",
                    Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun updateProfile() {
        val phone = phoneEditText.text.toString().trim()
        val address = addressEditText.text.toString().trim()

        val updates = hashMapOf<String, Any>(
            "phone" to phone,
            "address" to address
        )

        mDatabase.updateChildren(updates)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Update failed", Toast.LENGTH_SHORT).show()
                }
            }
    }
}