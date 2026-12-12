package com.qa.taskexpense.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.qa.taskexpense.R
import com.qa.taskexpense.data.Repository
import com.qa.taskexpense.data.Validators

class ExpenseActivity : AppCompatActivity() {

    private lateinit var etAmount: EditText
    private lateinit var etDescription: EditText
    private lateinit var tvReceipt: TextView
    private lateinit var tvLocation: TextView
    private lateinit var tvError: TextView

    private var receiptStatus = "No receipt"
    private var locationStatus = "No location"
    private var hasReceipt = false
    private var hasLocation = false

    private val cameraRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasReceipt = granted
            receiptStatus = if (granted) "Receipt attached" else "Camera permission denied"
            renderStatus()
        }

    private val locationRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasLocation = granted
            locationStatus = if (granted) "Location tagged" else "Location permission denied"
            renderStatus()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_expense)

        etAmount = findViewById(R.id.etAmount)
        etDescription = findViewById(R.id.etDescription)
        tvReceipt = findViewById(R.id.tvReceiptStatus)
        tvLocation = findViewById(R.id.tvLocationStatus)
        tvError = findViewById(R.id.tvAmountError)

        savedInstanceState?.let {
            receiptStatus = it.getString(KEY_RECEIPT, receiptStatus)
            locationStatus = it.getString(KEY_LOCATION, locationStatus)
            hasReceipt = it.getBoolean(KEY_HAS_RECEIPT)
            hasLocation = it.getBoolean(KEY_HAS_LOCATION)
        }
        renderStatus()

        findViewById<Button>(R.id.btnAttachReceipt).setOnClickListener {
            if (isGranted(Manifest.permission.CAMERA)) {
                hasReceipt = true
                receiptStatus = "Receipt attached"
                renderStatus()
            } else {
                cameraRequest.launch(Manifest.permission.CAMERA)
            }
        }
        findViewById<Button>(R.id.btnTagLocation).setOnClickListener {
            if (isGranted(Manifest.permission.ACCESS_FINE_LOCATION)) {
                hasLocation = true
                locationStatus = "Location tagged"
                renderStatus()
            } else {
                locationRequest.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        findViewById<Button>(R.id.btnSaveExpense).setOnClickListener { save() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_RECEIPT, receiptStatus)
        outState.putString(KEY_LOCATION, locationStatus)
        outState.putBoolean(KEY_HAS_RECEIPT, hasReceipt)
        outState.putBoolean(KEY_HAS_LOCATION, hasLocation)
    }

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun renderStatus() {
        tvReceipt.text = receiptStatus
        tvLocation.text = locationStatus
    }

    private fun save() {
        val (amount, error) = Validators.parseAmount(etAmount.text.toString())
        if (amount == null) {
            tvError.text = error
            tvError.visibility = View.VISIBLE
            return
        }
        Repository.addExpense(amount, etDescription.text.toString(), hasReceipt, hasLocation)
        finish()
    }

    private companion object {
        const val KEY_RECEIPT = "receipt"
        const val KEY_LOCATION = "location"
        const val KEY_HAS_RECEIPT = "hasReceipt"
        const val KEY_HAS_LOCATION = "hasLocation"
    }
}
