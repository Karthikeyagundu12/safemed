package com.example.safemedapp2

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class DashboardActivity : AppCompatActivity() {

    private val REQUEST_CAMERA = 1
    private val REQUEST_GALLERY = 2

    private lateinit var imagePreview: ImageView
    private lateinit var resultText: TextView
    private lateinit var loading: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        val btnCamera = findViewById<Button>(R.id.btnCamera)
        val btnGallery = findViewById<Button>(R.id.btnGallery)

        imagePreview = findViewById(R.id.imagePreview)
        resultText = findViewById(R.id.resultText)
        loading = findViewById(R.id.loading)

        btnCamera.setOnClickListener {
            if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

                requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
            } else {
                startActivityForResult(Intent(MediaStore.ACTION_IMAGE_CAPTURE), REQUEST_CAMERA)
            }
        }

        btnGallery.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK)
            intent.type = "image/*"
            startActivityForResult(intent, REQUEST_GALLERY)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK) return

        var bitmap: Bitmap? = null

        when (requestCode) {
            REQUEST_CAMERA -> {
                bitmap = data?.extras?.get("data") as? Bitmap
            }
            REQUEST_GALLERY -> {
                val uri: Uri? = data?.data
                if (uri != null) {
                    bitmap = MediaStore.Images.Media.getBitmap(contentResolver, uri)
                }
            }
        }

        if (bitmap != null) {
            imagePreview.setImageBitmap(bitmap)
            sendToAI(bitmap)
        } else {
            resultText.text = "Image failed ❌"
        }
    }

    private fun sendToAI(bitmap: Bitmap) {

        resultText.text = "Analyzing... ⏳"
        loading.visibility = View.VISIBLE

        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, stream)
        val byteArray = stream.toByteArray()

        val client = OkHttpClient()

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "image",
                "photo.jpg",
                byteArray.toRequestBody("image/*".toMediaTypeOrNull())
            )
            .build()

        val request = Request.Builder()
            .url("http://10.0.2.2:5000/predict") // ✅ FIXED
            .post(requestBody)
            .build()

        Thread {
            try {
                val response = client.newCall(request).execute()
                val responseData = response.body?.string()

                runOnUiThread {
                    loading.visibility = View.GONE

                    if (responseData == null) {
                        resultText.text = "Server error ❌"
                        return@runOnUiThread
                    }

                    val json = JSONObject(responseData)

                    if (json.has("prediction")) {

                        val prediction = json.getString("prediction")
                        val confidence = json.getDouble("confidence")

                        if (prediction == "Real") {
                            resultText.setTextColor(getColor(android.R.color.holo_green_light))
                            resultText.text =
                                "✅ Safe Medicine\nConfidence: ${"%.2f".format(confidence)}%"
                        } else {
                            resultText.setTextColor(getColor(android.R.color.holo_red_light))
                            resultText.text =
                                "❌ Fake Medicine\nConfidence: ${"%.2f".format(confidence)}%"
                        }

                    } else {
                        resultText.text = "Server Error ❌"
                    }
                }

            } catch (e: Exception) {
                runOnUiThread {
                    loading.visibility = View.GONE
                    resultText.text = "Error: ${e.message}"
                }
            }
        }.start()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults) // ✅ MUST ADD

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {

            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            startActivityForResult(intent, REQUEST_CAMERA)
        }
    }
}