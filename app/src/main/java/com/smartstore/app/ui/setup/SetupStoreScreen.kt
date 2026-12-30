package com.smartstore.app.ui.setup

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

/** Données saisies au premier lancement. À persister (DataStore / Room) dans le ViewModel. */
data class StoreSetup(
    val storeName: String,
    val businessType: String,
    val currencyCode: String,
    val languageTag: String,
    val phone: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?
)

data class Option(val code: String, val label: String)

val BUSINESS_TYPES = listOf(
    Option("retail", "تجارة تجزئة وسوبرماركت"),
    Option("grocery", "بقالة ومواد غذائية"),
    Option("electronics", "إلكترونيات وهواتف"),
    Option("clothing", "ملابس وأزياء"),
    Option("restaurant", "مطاعم ومقاهي"),
    Option("services", "خدمات وصيانة"),
    Option("pharmacy", "صيدليات ومستحضرات"),
    Option("wholesale", "تجارة جملة وتوزيع"),
    Option("general", "أنشطة تجارية عامة")
)

val CURRENCIES = listOf(
    Option("DZD", "دينار جزائري (دج)"),
    Option("MAD", "درهم مغربي (د.م)"),
    Option("TND", "دينار تونسي (د.ت)"),
    Option("EUR", "يورو (€)"),
    Option("USD", "دولار أمريكي ($)")
)

val LANGUAGES = listOf(
    Option("ar", "العربية"),
    Option("fr", "Français"),
    Option("en", "English")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupStoreScreen(
    onFinish: (StoreSetup) -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var storeName by rememberSaveable { mutableStateOf("") }
    var businessType by rememberSaveable { mutableStateOf(BUSINESS_TYPES.first().code) }
    var currency by rememberSaveable { mutableStateOf(CURRENCIES.first().code) }
    var language by rememberSaveable { mutableStateOf("ar") }
    var phone by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var longitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var locating by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }

    val nameError = storeName.isBlank()
    val phoneError = phone.isNotBlank() && !phone.matches(Regex("^[+0-9 ]{6,20}$"))
    val canContinue = !nameError && !phoneError

    // Récupère la position puis tente de la convertir en adresse lisible.
    @SuppressLint("MissingPermission")
    fun fetchLocation() {
        locating = true
        locationError = null
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            CancellationTokenSource().token
        ).addOnSuccessListener { loc ->
            locating = false
            if (loc == null) {
                locationError = "تعذّر تحديد الموقع، حاول في مكان مفتوح."
                return@addOnSuccessListener
            }
            latitude = loc.latitude
            longitude = loc.longitude
            try {
                val geocoder = Geocoder(context, Locale("ar"))
                @Suppress("DEPRECATION")
                val result = geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                val line = result?.firstOrNull()?.getAddressLine(0)
                if (!line.isNullOrBlank()) address = line
            } catch (_: Exception) {
                // Pas de géocodage disponible : on garde les coordonnées seules.
            }
        }.addOnFailureListener {
            locating = false
            locationError = "خطأ في تحديد الموقع: ${it.message ?: ""}"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) fetchLocation()
        else locationError = "صلاحية الموقع مرفوضة. يمكنك كتابة العنوان يدوياً."
    }

    fun onLocationClick() {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) fetchLocation()
        else permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("إعداد المتجر") })
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = {
                        onFinish(
                            StoreSetup(
                                storeName = storeName.trim(),
                                businessType = businessType,
                                currencyCode = currency,
                                languageTag = language,
                                phone = phone.trim(),
                                address = address.trim(),
                                latitude = latitude,
                                longitude = longitude
                            )
                        )
                    },
                    enabled = canContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) { Text("متابعة") }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .fillMaxSize()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = { Text("اسم المتجر *") },
                singleLine = true,
                isError = storeName.isNotEmpty() && nameError,
                modifier = Modifier.fillMaxWidth()
            )

            SelectField(
                label = "نوع النشاط التجاري",
                options = BUSINESS_TYPES,
                selectedCode = businessType,
                onSelect = { businessType = it }
            )

            SelectField(
                label = "العملة",
                options = CURRENCIES,
                selectedCode = currency,
                onSelect = { currency = it }
            )

            SelectField(
                label = "اللغة",
                options = LANGUAGES,
                selectedCode = language,
                onSelect = { language = it }
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("رقم هاتف المتجر") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                ),
                isError = phoneError,
                supportingText = {
                    if (phoneError) Text("رقم الهاتف غير صحيح")
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("العنوان") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = { onLocationClick() },
                enabled = !locating,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (locating) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 8.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.LocationOn, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (latitude != null) "تحديث الموقع الحالي" else "استخدام موقعي الحالي")
            }

            locationError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            latitude?.let { lat ->
                longitude?.let { lng ->
                    Text(
                        "الإحداثيات: ${"%.5f".format(lat)}, ${"%.5f".format(lng)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectField(
    label: String,
    options: List<Option>,
    selectedCode: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.code == selectedCode }?.label ?: ""

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelect(option.code)
                        expanded = false
                    }
                )
            }
        }
    }
}
