package com.example.safemedapp2

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {

    private val REQUEST_IMAGE_CAPTURE = 1
    private val REQUEST_IMAGE_PICK = 2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val cameraBtn = findViewById<Button>(R.id.btnCheck)
        val galleryBtn = findViewById<Button>(R.id.btnGallery)
        val resultText = findViewById<TextView>(R.id.resultText)

        // 📸 Camera
        cameraBtn.setOnClickListener {
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            try {
                startActivityForResult(intent, REQUEST_IMAGE_CAPTURE)
            } catch (e: Exception) {
                resultText.text = "Camera not available ❌"
            }
        }

        // 🖼 Gallery
        galleryBtn.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK)
            intent.type = "image/*"
            startActivityForResult(intent, REQUEST_IMAGE_PICK)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        val resultText = findViewById<TextView>(R.id.resultText)

        if (resultCode == RESULT_OK) {

            var bitmap: Bitmap? = null

            if (requestCode == REQUEST_IMAGE_CAPTURE) {
                bitmap = data?.extras?.get("data") as? Bitmap
            }

            if (requestCode == REQUEST_IMAGE_PICK) {
                val imageUri: Uri? = data?.data
                bitmap = MediaStore.Images.Media.getBitmap(this.contentResolver, imageUri)
            }

            if (bitmap != null) {

                resultText.text = "Processing Image... ⏳"

                val stream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, stream)
                val byteArray = stream.toByteArray()

                sendToAI(byteArray, resultText)

            } else {
                resultText.text = "Failed ❌"
            }
        }
    }

    private fun sendToAI(byteArray: ByteArray, resultText: TextView) {

        val client = OkHttpClient()

        val requestFile = byteArray.toRequestBody("image/*".toMediaType())

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", "photo.jpg", requestFile)
            .build()

        val url = "http://10.0.2.2:5000/predict"  // emulator

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        Thread {
            try {
                val response = client.newCall(request).execute()
                val responseData = response.body?.string()

                runOnUiThread {
                    resultText.text = formatResult(responseData)
                }

            } catch (e: Exception) {
                runOnUiThread {
                    resultText.text = "Error: ${e.message}"
                }
            }
        }.start()
    }

    private fun formatResult(json: String?): String {
        return try {
            val prediction = json?.substringAfter("\"prediction\":\"")?.substringBefore("\"")
            val confidence = json?.substringAfter("\"confidence\":")?.substringBefore("}")

            if (prediction == "Real") {
                "✅ Safe Medicine\nConfidence: $confidence%"
            } else {
                "❌ Fake Medicine\nConfidence: $confidence%"
            }
        } catch (e: Exception) {
            "AI Result: $json"
        }
    }
}