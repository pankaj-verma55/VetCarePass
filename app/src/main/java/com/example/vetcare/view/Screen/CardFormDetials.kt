package com.example.vetcare.view.Screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vetcare.ViewModel.PartnerListingUiState
import com.example.vetcare.utils.ChipGridSelector
import com.example.vetcare.utils.ClockTimeRangeField
import com.example.vetcare.utils.OpenDaysPickerField

// =========================================================================
// 1. VETERINARY DOCTOR & CLINI-
//
// FORM (Custom Sections + Clock + URL + 10-digit Phone)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClinicFormSection(
    uiState: PartnerListingUiState,
    onTextChange: (String, String) -> Unit,
    onBoolChange: (String, Boolean) -> Unit
) {
    val packages = listOf("Full Grooming", "Bath & Brush", "Spa & Haircut", "Nail & Ear Care")
    val qualifications = listOf("BVSc & AH", "MVSc", "PhD Vet", "Diploma")
    val specialties = listOf("General Vet", "Surgery", "Vaccination", "Dental", "Dermatology")

    // Card 1: Doctor Credentials
    FormCardContainer(title = "DOCTOR PROFILE") {
        CustomTextField(
            label = "Doctor Name *",
            placeholder = "e.g., Full Name",
            value = uiState.textValues["doctorName"].orEmpty(),
            onValueChange = { onTextChange("doctorName", it) }
        )

        CustomTextField(
            label = "Experience *",
            placeholder = "e.g., 5 yrs exp",
            value = uiState.textValues["experience"].orEmpty(),
            onValueChange = { onTextChange("experience", it) }
        )
        UrlLinkField(
            label = "Image Link *",
            placeholder = "Dr. Profile Image Link",
            value = uiState.textValues["imageUrl"].orEmpty(),
            onValueChange = { onTextChange("imageUrl", it) }
        )

        Text(
            "Specialty *",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF475569)
        )
        CustomTextField(
            label = "Specialty *",
            placeholder = "e.g., Specialist",
            value = uiState.textValues["specialist"].orEmpty(),
            onValueChange = { onTextChange("specialist", it) }
        )

//        Text(
//            "Qualification *",
//            fontSize = 11.sp,
//            fontWeight = FontWeight.SemiBold,
//            color = Color(0xFF475569)
//        )
//        ChipGridSelector(
//            options = qualifications,
//            selectedValue = uiState.textValues["qualification"].orEmpty(),
//            selectedColor = Color(0xFF0F766E),
//            onSelect = { onTextChange("qualification", it) }
//        )


//        Text(
//            "Primary Category *",
//            fontSize = 11.sp,
//            fontWeight = FontWeight.SemiBold,
//            color = Color(0xFF475569)
//        )
//        ChipGridSelector(
//            options = packages,
//            selectedValue = uiState.textValues["category"].orEmpty(),
//            selectedColor = Color(0xFF1E3A5F),
//            onSelect = { onTextChange("category", it) }
//        )

        CustomTextField(
            label = "About Doctor *",
            placeholder = "e.g., About Doctor",
            value = uiState.textValues["about"].orEmpty(),
            onValueChange = { onTextChange("about", it) }
        )



    }

    // Card 2: Clinic Details, Fee & Clock Picker
    FormCardContainer(title = "CLINIC & TIMINGS") {
        CustomTextField(
            label = "Clinic / Hospital Name *",
            placeholder = "Enter clinic name",
            value = uiState.textValues["clinicName"].orEmpty(),
            onValueChange = { onTextChange("clinicName", it) }
        )

        CustomNumberField(
            label = "Consultation Fee (₹) *",
            placeholder = "e.g.,₹ 500",
            value = uiState.textValues["consultationFee"].orEmpty(),
            onValueChange = { onTextChange("consultationFee", it) }
        )

        OpenDaysPickerField(
            label = "Open Days *",
            value = uiState.textValues["openDays"].orEmpty(),
            onDaysSelected = { onTextChange("openDays", it) }
        )

        ClockTimeRangeField(
            label = "Clinic Timings *",
            value = uiState.textValues["timings"].orEmpty(),
            onTimeRangeSelected = { onTextChange("timings", it) }
        )

        ToggleRowItem(
            label = "24/7 Emergency Available",
            checked = uiState.boolValues["isEmergency"] ?: false,
            onCheckedChange = { onBoolChange("isEmergency", it) }
        )
    }

    // Card 3: Contact, Address & Website/Maps Link
    FormCardContainer(title = "CONTACT & LOCATION") {
        TenDigitPhoneField(
            label = "Contact Phone *",
            value = uiState.textValues["phone"].orEmpty(),
            onValueChange = { onTextChange("phone", it) }
        )

        CustomTextField(
            label = "Clinic Address *",
            placeholder = "Enter sector, city",
            value = uiState.textValues["address"].orEmpty(),
            onValueChange = { onTextChange("address", it) }
        )
    }
}

// =========================================================================
// 2. GROOMING SALON & SPA FORM (Different Layout + Conditional Home Service)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroomingFormSection(
    uiState: PartnerListingUiState,
    onTextChange: (String, String) -> Unit,
    onBoolChange: (String, Boolean) -> Unit
) {
    val packages = listOf("Full Grooming", "Bath & Brush", "Spa & Haircut", "Nail & Ear Care")
    val supportsHome = uiState.boolValues["supportsHomeService"] ?: false

    FormCardContainer(title = "SALON DETAILS") {
        CustomTextField(
            label = "Salon / Spa Name *",
            placeholder = "Enter salon name",
            value = uiState.textValues["name"].orEmpty(),
            onValueChange = { onTextChange("name", it) }
        )

        Text(
            "Primary Category *",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF475569)
        )
        ChipGridSelector(
            options = packages,
            selectedValue = uiState.textValues["category"].orEmpty(),
            selectedColor = Color(0xFF1E3A5F),
            onSelect = { onTextChange("category", it) }
        )

        CustomTextField(
            label = "Services Included *",
            placeholder = "e.g., Bath, Haircut, Nail Trim",
            value = uiState.textValues["servicesSummary"].orEmpty(),
            onValueChange = { onTextChange("servicesSummary", it) }
        )

        CustomNumberField(
            label = "Base Price Medium Pet (₹) *",
            placeholder = "e.g., 1199",
            value = uiState.textValues["basePriceMedium"].orEmpty(),
            onValueChange = { onTextChange("basePriceMedium", it) }
        )
    }

    FormCardContainer(title = "HOME VISIT & CONTACT") {
        ToggleRowItem(
            label = "Supports Home Grooming Service",
            checked = supportsHome,
            onCheckedChange = { onBoolChange("supportsHomeService", it) }
        )

        // Extra field appears dynamically only when Home Service is enabled
        AnimatedVisibility(visible = supportsHome) {
            CustomNumberField(
                label = "Home Visit Extra Charge (₹)",
                placeholder = "e.g., 200",
                value = uiState.textValues["homeVisitCharge"].orEmpty(),
                onValueChange = { onTextChange("homeVisitCharge", it) }
            )
        }

        TenDigitPhoneField(
            label = "Salon Phone *",
            value = uiState.textValues["phone"].orEmpty(),
            onValueChange = { onTextChange("phone", it) }
        )

        CustomTextField(
            label = "Salon Location *",
            placeholder = "Enter area, city",
            value = uiState.textValues["location"].orEmpty(),
            onValueChange = { onTextChange("location", it) }
        )

        UrlLinkField(
            label = "Instagram / Portfolio URL",
            placeholder = "https://instagram.com/...",
            value = uiState.textValues["websiteUrl"].orEmpty(),
            onValueChange = { onTextChange("websiteUrl", it) }
        )
    }
}

// =========================================================================
// 3. BOARDING & PET HOTEL FORM
// =========================================================================
@Composable
fun BoardingFormSection(
    uiState: PartnerListingUiState,
    onTextChange: (String, String) -> Unit,
    onBoolChange: (String, Boolean) -> Unit
) {
    FormCardContainer(title = "BOARDING FACILITY") {
        CustomTextField(
            label = "Hostel / Hotel Name *",
            placeholder = "Enter boarding facility name",
            value = uiState.textValues["name"].orEmpty(),
            onValueChange = { onTextChange("name", it) }
        )
        CustomTextField(
            label = "Category *",
            placeholder = "e.g., Dog Hostel, Cat Boarding",
            value = uiState.textValues["category"].orEmpty(),
            onValueChange = { onTextChange("category", it) }
        )
        CustomTextField(
            label = "Amenities *",
            placeholder = "e.g., AC Kennels, CCTV, Play Area",
            value = uiState.textValues["amenities"].orEmpty(),
            onValueChange = { onTextChange("amenities", it) }
        )
        CustomNumberField(
            label = "Price Per Night (₹) *",
            placeholder = "e.g., 899",
            value = uiState.textValues["pricePerNight"].orEmpty(),
            onValueChange = { onTextChange("pricePerNight", it) }
        )
        TenDigitPhoneField(
            label = "Contact Phone *",
            value = uiState.textValues["phone"].orEmpty(),
            onValueChange = { onTextChange("phone", it) }
        )
        CustomTextField(
            label = "Location / Sector *",
            placeholder = "Enter sector, city",
            value = uiState.textValues["location"].orEmpty(),
            onValueChange = { onTextChange("location", it) }
        )
    }
}

// =========================================================================
// SHARED SMART INPUT WIDGETS (10-Digit Phone, Clock Picker, URL, Number)
// =========================================================================
@Composable
private fun FormCardContainer(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F766E),
                letterSpacing = 0.6.sp
            )
            content()
        }
    }
}

@Composable
private fun CustomTextField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, fontSize = 12.sp, color = Color(0xFF94A3B8)) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CustomNumberField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter { it.isDigit() }) }, // Numbers only
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, fontSize = 12.sp, color = Color(0xFF94A3B8)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TenDigitPhoneField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    val isError = value.isNotEmpty() && value.length != 10
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(input.filter { it.isDigit() }.take(10)) // Hard stop at 10 digits
        },
        label = { Text(label, fontSize = 12.sp) },
        placeholder = {
            Text(
                "10-digit mobile number",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Phone,
                contentDescription = null,
                tint = Color(0xFF0F766E),
                modifier = Modifier.size(18.dp)
            )
        },
        supportingText = {
            Text(
                text = if (isError) "Enter exact 10 digits (${value.length}/10)" else "${value.length}/10 digits",
                fontSize = 11.sp,
                color = if (isError) Color(0xFFB91C1C) else Color(0xFF64748B)
            )
        },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun UrlLinkField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, fontSize = 12.sp, color = Color(0xFF94A3B8)) },
        leadingIcon = {
            Icon(
                Icons.Default.Link,
                contentDescription = null,
                tint = Color(0xFF1E3A5F),
                modifier = Modifier.size(18.dp)
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ToggleRowItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1E293B),
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFF0F766E)
                )
            )
        }
    }
}