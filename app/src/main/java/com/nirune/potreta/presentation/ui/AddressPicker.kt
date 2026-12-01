package com.nirune.potreta.presentation.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nirune.potreta.R
import com.nirune.potreta.stamp.AddressFavorites
import com.nirune.potreta.stamp.AddressResolver
import com.nirune.potreta.stamp.LocationProvider
import com.nirune.potreta.stamp.NearbyPlace
import com.nirune.potreta.stamp.NearbyPlaces
import com.nirune.potreta.stamp.NearbyResult
import com.nirune.potreta.stamp.localized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State for the nearby-address picker: GPS address, Overpass places and local
 * favorites, plus the search filter that never touches the network.
 */
class AddressPickerModel(
    private val appContext: Context,
    private val scope: CoroutineScope
) {
    enum class PlacesStatus { IDLE, LOADING, FAILED, OK }

    var subtitle by mutableStateOf("")
        private set
    var gpsAddress by mutableStateOf<String?>(null)
        private set
    var places by mutableStateOf<List<NearbyPlace>>(emptyList())
        private set
    var placesStatus by mutableStateOf(PlacesStatus.IDLE)
        private set
    var query by mutableStateOf("")
    var favorites by mutableStateOf<List<String>>(AddressFavorites.load(appContext))
        private set

    private var point: DoubleArray? = null
    private val addressCache = HashMap<String, String?>()

    val filteredPlaces: List<NearbyPlace>
        get() = if (query.isBlank()) {
            places
        } else {
            places.filter { it.name.contains(query, ignoreCase = true) }
        }

    fun loadForCamera(point: DoubleArray?, accuracyMeters: Int?) {
        if (point == null || point.size < 2) {
            noLocation()
            return
        }
        subtitle = accuracyMeters?.let {
            appContext.localized().getString(R.string.address_accuracy, it)
        } ?: ""
        loadPoint(point)
    }

    fun loadForGallery(photoGps: DoubleArray?) {
        if (photoGps != null && photoGps.size >= 2) {
            subtitle = appContext.localized().getString(R.string.address_from_photo_gps)
            loadPoint(photoGps)
            return
        }
        if (!hasLocationPermission()) {
            subtitle = appContext.localized().getString(R.string.address_location_denied)
            point = null
            return
        }
        subtitle = appContext.localized().getString(R.string.address_location_now)
        scope.launch {
            val location = withContext(Dispatchers.IO) {
                runCatching { LocationProvider.currentLocation(appContext) }.getOrNull()
            }
            if (location == null) noLocation() else loadPoint(location)
        }
    }

    fun refresh() {
        point?.let { loadPoint(it) }
    }

    fun toggleFavorite(text: String) {
        favorites = AddressFavorites.toggle(appContext, text)
    }

    private fun noLocation() {
        subtitle = appContext.localized().getString(R.string.address_location_unavailable)
        point = null
        gpsAddress = null
        placesStatus = PlacesStatus.IDLE
    }

    private fun loadPoint(newPoint: DoubleArray) {
        point = newPoint
        val key = NearbyPlaces.cacheKey(newPoint[0], newPoint[1])
        gpsAddress = addressCache[key]
        if (gpsAddress == null) {
            scope.launch {
                val resolved = withContext(Dispatchers.IO) {
                    runCatching {
                        AddressResolver.resolve(appContext, newPoint[0], newPoint[1])
                    }.getOrNull()
                }
                addressCache[key] = resolved
                val current = point
                if (current != null && NearbyPlaces.cacheKey(current[0], current[1]) == key) {
                    gpsAddress = resolved
                }
            }
        }
        placesStatus = PlacesStatus.LOADING
        scope.launch {
            when (val result = NearbyPlaces.fetch(appContext, newPoint[0], newPoint[1])) {
                is NearbyResult.Ok -> {
                    places = result.places
                    placesStatus = if (result.places.isEmpty()) {
                        PlacesStatus.IDLE
                    } else {
                        PlacesStatus.OK
                    }
                }
                NearbyResult.Failed -> placesStatus = PlacesStatus.FAILED
                NearbyResult.Skipped -> {
                    if (placesStatus == PlacesStatus.LOADING) placesStatus = PlacesStatus.IDLE
                }
            }
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
}

/**
 * In-sheet address chooser. Replaces the sheet content instead of stacking a
 * second ModalBottomSheet. Picking a row returns the text to fill the manual
 * address column through the sheet's own editing path.
 */
@Composable
fun AddressPickerView(
    model: AddressPickerModel,
    photoGps: DoubleArray?,
    cameraPoint: DoubleArray?,
    cameraAccuracyMeters: Int?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(photoGps, cameraPoint) {
        if (cameraPoint != null) {
            model.loadForCamera(cameraPoint, cameraAccuracyMeters)
        } else {
            model.loadForGallery(photoGps)
        }
    }
    var savedQuery by rememberSaveable { mutableStateOf(model.query) }
    LaunchedEffect(savedQuery) { model.query = savedQuery }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.address_pick_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { model.refresh() }) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.address_reload),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.common_back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (model.subtitle.isNotBlank()) {
            Text(
                text = model.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        OutlinedTextField(
            value = savedQuery,
            onValueChange = {
                savedQuery = it
                model.query = it
            },
            placeholder = { Text(stringResource(R.string.address_search_placeholder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .heightIn(max = 400.dp)
        ) {
            if (model.favorites.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.address_favorites)) }
                items(model.favorites) { text ->
                    AddressPickerRow(
                        title = text,
                        subtitle = null,
                        bold = false,
                        bookmarked = true,
                        onClick = { onPick(text) },
                        onBookmark = { model.toggleFavorite(text) }
                    )
                }
            }
            model.gpsAddress?.let { address ->
                item { SectionHeader(stringResource(R.string.address_from_gps)) }
                item {
                    AddressPickerRow(
                        title = address,
                        subtitle = null,
                        bold = false,
                        bookmarked = model.favorites.contains(address),
                        onClick = { onPick(address) },
                        onBookmark = { model.toggleFavorite(address) }
                    )
                }
            }
            when (model.placesStatus) {
                AddressPickerModel.PlacesStatus.LOADING -> {
                    item { SectionHeader(stringResource(R.string.address_nearby)) }
                    item {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(16.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                AddressPickerModel.PlacesStatus.FAILED -> {
                    item { SectionHeader(stringResource(R.string.address_nearby)) }
                    item {
                        Text(
                            text = stringResource(R.string.address_nearby_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    }
                }
                AddressPickerModel.PlacesStatus.OK -> {
                    if (model.filteredPlaces.isNotEmpty()) {
                        item { SectionHeader(stringResource(R.string.address_nearby)) }
                        items(model.filteredPlaces) { place ->
                            AddressPickerRow(
                                title = place.name,
                                subtitle = buildString {
                                    append("${place.distanceMeters} m")
                                    if (!place.street.isNullOrBlank()) {
                                        append(" · ")
                                        append(place.street)
                                    }
                                },
                                bold = true,
                                bookmarked = model.favorites.contains(place.name),
                                onClick = {
                                    val base = model.gpsAddress
                                    onPick(
                                        if (base.isNullOrBlank()) place.name
                                        else "${place.name}, $base"
                                    )
                                },
                                onBookmark = { model.toggleFavorite(place.name) }
                            )
                        }
                    }
                }
                AddressPickerModel.PlacesStatus.IDLE -> Unit
            }
        }
    }
}

/**
 * Entry row that opens the nearby-address picker, placed right below the manual
 * address column.
 */
@Composable
fun NearbyPickerEntry(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_location),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.address_pick_nearby),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Favorite addresses for the manual address field: a toggle that saves or removes
 * the text currently typed, plus the saved list. Tapping a saved row fills the field.
 */
@Composable
fun ManualAddressFavorites(currentText: String, onPick: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    var favorites by remember { mutableStateOf(AddressFavorites.load(context)) }
    val trimmed = currentText.trim()
    val saved = trimmed.isNotEmpty() && favorites.contains(trimmed)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = trimmed.isNotEmpty()) {
                    favorites = AddressFavorites.toggle(context, trimmed)
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tint = if (trimmed.isEmpty()) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.primary
            }
            Icon(
                painter = painterResource(
                    id = if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
                ),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = tint
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (saved) R.string.address_remove_favorite
                    else R.string.address_save_favorite
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = tint
            )
        }
        if (favorites.isNotEmpty()) {
            SectionHeader(stringResource(R.string.address_favorites))
            favorites.forEach { text ->
                AddressPickerRow(
                    title = text,
                    subtitle = null,
                    bold = false,
                    bookmarked = true,
                    onClick = { onPick(text) },
                    onBookmark = { favorites = AddressFavorites.toggle(context, text) }
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun AddressPickerRow(
    title: String,
    subtitle: String?,
    bold: Boolean,
    bookmarked: Boolean,
    onClick: () -> Unit,
    onBookmark: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (bold) FontWeight.SemiBold else null,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onBookmark) {
            Icon(
                painter = painterResource(
                    id = if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
                ),
                contentDescription = stringResource(
                    if (bookmarked) R.string.address_remove_favorite_desc
                    else R.string.address_add_favorite_desc
                ),
                modifier = Modifier.size(20.dp),
                tint = if (bookmarked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
