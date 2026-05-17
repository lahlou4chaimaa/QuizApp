package com.example.lahlou_quizapp_supabase;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.lahlou_quizapp_supabase.handlers.MapHandler;
import com.example.lahlou_quizapp_supabase.services.LocationService;
import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MapActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity_Debug";
    private static final int LOCATION_PERMISSION_CODE = 300;

    private GoogleMap googleMap;
    private LocationService locationService;
    private MapHandler mapHandler;
    private boolean mapReady = false;

    private final Map<Marker, MapHandler.PlayerLocation> markerPlayerMap = new HashMap<>();


    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);

        locationService = new LocationService(this);
        mapHandler      = new MapHandler(this);


        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager()
                        .findFragmentById(R.id.map);

        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        } else {
            Toast.makeText(this, "Erreur : fragment de carte introuvable", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onMapReady(GoogleMap map) {
        Log.d(TAG, "onMapReady: La carte est chargée et prête.");
        this.googleMap = map;
        mapReady = true;

        // 1. Activer le point bleu natif de Google (My Location Layer)
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            googleMap.setMyLocationEnabled(true);
        }

        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(true);

        // 2. Gérer le clic sur les marqueurs pour afficher la fiche
        googleMap.setOnMarkerClickListener(marker -> {
            MapHandler.PlayerLocation player = markerPlayerMap.get(marker);
            if (player != null) {
                showPlayerCard(player);
                return true;
            }
            return false;
        });

        // 3. Charger les candidats depuis Supabase
        loadAllPlayers();

        // 4. Demander la position actuelle pour zoomer dessus
        requestMyLocation();
    }

    private void loadAllPlayers() {
        Log.d(TAG, "loadAllPlayers: Appel au MapHandler pour récupérer les positions...");
        mapHandler.getAllPlayersLocations(new MapHandler.MapCallback() {
            @Override
            public void onSuccess(List<MapHandler.PlayerLocation> players) {
                if (!mapReady || googleMap == null) return;

                Log.d(TAG, "onSuccess: Nombre de candidats reçus de Supabase = " + players.size());

                if (players.isEmpty()) {
                    Toast.makeText(MapActivity.this, "Aucun autre candidat trouvé sur la carte", Toast.LENGTH_LONG).show();
                    return;
                }

                LatLngBounds.Builder builder = new LatLngBounds.Builder();
                int markersAdded = 0;

                for (MapHandler.PlayerLocation player : players) {
                    // Log de vérification pour chaque joueur
                    Log.d(TAG, "Ajout marqueur: " + player.prenom + " " + player.nom + " [" + player.latLng.latitude + ", " + player.latLng.longitude + "]");

                    Marker marker = googleMap.addMarker(new MarkerOptions()
                            .position(player.latLng)
                            .title(player.getTitle())
                            .snippet(player.getSnippet())
                            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET)));

                    if (marker != null) {
                        markerPlayerMap.put(marker, player);
                        builder.include(player.latLng);
                        markersAdded++;
                    }
                }

                // Ajuster la caméra pour voir tous les marqueurs
                if (markersAdded > 0) {
                    try {
                        googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 150));
                    } catch (Exception e) {
                        // Si un seul marqueur ou erreur de calcul de bounds
                        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(players.get(0).latLng, 8f));
                    }
                }
            }

            @Override
            public void onError(String message) {
                Log.e(TAG, "onError Supabase: " + message);
                Toast.makeText(MapActivity.this, "Erreur chargement joueurs : " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void requestMyLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            showMyLocation();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] p, @NonNull int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == LOCATION_PERMISSION_CODE && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                googleMap.setMyLocationEnabled(true);
            }
            showMyLocation();
        }
    }

    private void showMyLocation() {
        locationService.getLastKnownLocation(location -> {
            if (location == null) {
                Log.w(TAG, "showMyLocation: Impossible de récupérer la dernière position connue (null).");
                return;
            }
            if (!mapReady || googleMap == null) return;

            LatLng me = new LatLng(location.getLatitude(), location.getLongitude());
            Log.d(TAG, "Ma position actuelle: " + me.latitude + ", " + me.longitude);

            googleMap.addMarker(new MarkerOptions()
                    .position(me)
                    .title("📍 Ma position")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));

            // Zoomer sur moi au démarrage
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(me, 12f));
        });
    }

    private void showPlayerCard(MapHandler.PlayerLocation player) {
        // CALCUL : On transforme les points (290) en nombre de questions (29)
        int nbQuestionsCorrectes = player.scoreMax;

        String message = "📧  " + player.email + "\n\n"
                + "🏆  Score : " + nbQuestionsCorrectes + " / " + Constants.TOTAL_QUESTIONS + "\n\n"
                + "📍  Coordonnées : \n" + String.format("%.5f", player.latLng.latitude)
                + ", " + String.format("%.5f", player.latLng.longitude);

        new AlertDialog.Builder(this)
                .setTitle("Fiche du Candidat")
                .setMessage(message)
                .setPositiveButton("Fermer", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationService != null) locationService.stopLocationUpdates();
    }
}