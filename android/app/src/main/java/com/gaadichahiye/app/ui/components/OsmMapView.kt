package com.gaadichahiye.app.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gaadichahiye.app.data.FirebaseConfig
import com.gaadichahiye.app.data.GeoPoint
import com.gaadichahiye.app.data.JsonValue
import com.gaadichahiye.app.data.MatchType
import com.gaadichahiye.app.data.SimpleJson
import com.gaadichahiye.app.data.VehicleMatch
import com.gaadichahiye.app.ui.theme.GcColors

private class MapJsBridge(private val onSelectVehicle: (String) -> Unit) {
    @JavascriptInterface
    fun selectVehicle(vehicleId: String) {
        onSelectVehicle(vehicleId)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OsmLeafletMapView(
    fromPoint: GeoPoint?,
    fromRadiusKm: Double,
    toPoint: GeoPoint?,
    toRadiusKm: Double,
    matches: List<VehicleMatch>,
    onVehicleTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var tileError by remember { mutableStateOf(false) }

    val payloadJson = remember(fromPoint, fromRadiusKm, toPoint, toRadiusKm, matches) {
        val markerItems = matches.map { m ->
            val color = when {
                m.matchType == MatchType.ROUTE_MATCH -> "#059669"
                m.matchType == MatchType.OPEN_ROUTE -> "#E86A00"
                else -> "#0F2942"
            }
            SimpleJson.obj(
                "id" to SimpleJson.str(m.vehicle.vehicleId),
                "title" to SimpleJson.str(m.vehicle.title),
                "number" to SimpleJson.str(m.vehicle.vehicleNumber),
                "rate" to SimpleJson.num(m.vehicle.pricePerKm.toInt()),
                "cap" to SimpleJson.num(m.vehicle.capacityKg.toInt()),
                "lat" to SimpleJson.num(m.vehicle.currentLat),
                "lng" to SimpleJson.num(m.vehicle.currentLng),
                "color" to SimpleJson.str(color),
                "city" to SimpleJson.str(m.vehicle.displayLocation)
            )
        }
        val root = SimpleJson.obj(
            "from" to (fromPoint?.let {
                SimpleJson.obj(
                    "lat" to SimpleJson.num(it.lat),
                    "lng" to SimpleJson.num(it.lng),
                    "label" to SimpleJson.str(it.label),
                    "radiusKm" to SimpleJson.num(fromRadiusKm)
                )
            } ?: JsonValue.JsonNull),
            "to" to (toPoint?.let {
                SimpleJson.obj(
                    "lat" to SimpleJson.num(it.lat),
                    "lng" to SimpleJson.num(it.lng),
                    "label" to SimpleJson.str(it.label),
                    "radiusKm" to SimpleJson.num(toRadiusKm)
                )
            } ?: JsonValue.JsonNull),
            "vehicles" to JsonValue.JsonArray(markerItems)
        )
        SimpleJson.stringify(root)
    }

    val html = remember(payloadJson) { buildLeafletHtml(payloadJson) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFE6EEF6))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.userAgentString = "${settings.userAgentString} ${FirebaseConfig.USER_AGENT}"
                    addJavascriptInterface(MapJsBridge(onVehicleTap), "GcBridge")
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == false &&
                                request.url.toString().contains("tile.openstreetmap.org")
                            ) {
                                tileError = true
                            } else if (request?.url.toString().contains("unpkg.com")) {
                                tileError = true
                            }
                        }
                    }
                    loadDataWithBaseURL("https://gaadichahiye-pushp.web.app/", html, "text/html", "UTF-8", null)
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL("https://gaadichahiye-pushp.web.app/", html, "text/html", "UTF-8", null)
            }
        )

        // Legend bar
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            color = Color.White.copy(alpha = 0.94f),
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 2.dp
        ) {
            Text(
                text = "● Route Match   ● Open Route   ● Pickup   (${matches.size})",
                style = MaterialTheme.typography.labelSmall,
                color = GcColors.NavyDeep,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        if (tileError) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                color = GcColors.AmberSoft,
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Map tiles unreachable on this network.",
                        style = MaterialTheme.typography.labelMedium,
                        color = GcColors.AmberDark
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Switch to List View to inspect all ${matches.size} matching vehicles and contact owners directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GcColors.TextPrimary
                    )
                }
            }
        }
    }
}

private fun buildLeafletHtml(payloadJson: String): String {
    val safeJson = payloadJson.replace("</", "<\\/")
    return """
<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
  <style>
    html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #e6eef6; font-family: sans-serif; }
    .fallback { padding: 24px; color: #0f2942; font-size: 14px; text-align: center; }
    .gc-btn { background: #0f2942; color: #fff; border: none; border-radius: 6px; padding: 6px 10px; margin-top: 6px; font-weight: 600; }
  </style>
</head>
<body>
  <div id="map"></div>
  <script id="gc-data" type="application/json">$safeJson</script>
  <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
  <script>
    (function() {
      var data = JSON.parse(document.getElementById('gc-data').textContent || '{}');
      var container = document.getElementById('map');
      if (typeof L === 'undefined') {
        container.innerHTML = '<div class="fallback"><b>Offline / Map CDN blocked</b><br/>Showing ' +
          ((data.vehicles || []).length) + ' matched vehicles in List View.</div>';
        return;
      }
      var map = L.map('map', { zoomControl: true }).setView([20.5937, 78.9629], 5);
      L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 18,
        attribution: '&copy; OpenStreetMap'
      }).addTo(map);
      var bounds = [];

      if (data.from && typeof data.from.lat === 'number') {
        var fp = [data.from.lat, data.from.lng];
        bounds.push(fp);
        L.circle(fp, {
          radius: (data.from.radiusKm || 5) * 1000,
          color: '#0F2942',
          fillColor: '#0F2942',
          fillOpacity: 0.12,
          weight: 2
        }).addTo(map);
        L.circleMarker(fp, { radius: 8, color: '#ffffff', weight: 2, fillColor: '#0F2942', fillOpacity: 1 })
          .bindPopup('<b>Pickup:</b> ' + escapeHtml(data.from.label || 'From')).addTo(map);
      }

      if (data.to && typeof data.to.lat === 'number') {
        var tp = [data.to.lat, data.to.lng];
        bounds.push(tp);
        L.circle(tp, {
          radius: (data.to.radiusKm || 5) * 1000,
          color: '#E86A00',
          fillColor: '#E86A00',
          fillOpacity: 0.12,
          weight: 2,
          dashArray: '6,4'
        }).addTo(map);
        L.circleMarker(tp, { radius: 8, color: '#ffffff', weight: 2, fillColor: '#E86A00', fillOpacity: 1 })
          .bindPopup('<b>Destination:</b> ' + escapeHtml(data.to.label || 'To')).addTo(map);
      }

      (data.vehicles || []).forEach(function(v) {
        if (typeof v.lat !== 'number' || typeof v.lng !== 'number') return;
        var pt = [v.lat, v.lng];
        bounds.push(pt);
        var marker = L.circleMarker(pt, {
          radius: 9,
          color: '#ffffff',
          weight: 2,
          fillColor: v.color || '#059669',
          fillOpacity: 0.96
        }).addTo(map);
        var html = '<b>' + escapeHtml(v.title) + '</b><br/>' +
          escapeHtml(v.number) + ' · ₹' + v.rate + '/km · ' + v.cap + ' kg<br/>' +
          escapeHtml(v.city) + '<br/>' +
          '<button class="gc-btn" onclick="if(window.GcBridge){GcBridge.selectVehicle(\'' +
          escapeAttr(v.id) + '\');}">View Details</button>';
        marker.bindPopup(html);
      });

      if (bounds.length === 1) {
        map.setView(bounds[0], 11);
      } else if (bounds.length > 1) {
        map.fitBounds(bounds, { padding: [36, 36], maxZoom: 13 });
      }

      function escapeHtml(s) {
        return String(s || '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
      }
      function escapeAttr(s) {
        return String(s || '').replace(/[^A-Za-z0-9_-]/g, '');
      }
    })();
  </script>
</body>
</html>
""".trimIndent()
}
