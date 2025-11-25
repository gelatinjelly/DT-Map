package com.example.startup_project;

// 필요한 안드로이드 및 외부 라이브러리 클래스들
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.kakao.vectormap.KakaoMap;
import com.kakao.vectormap.KakaoMapReadyCallback;
import com.kakao.vectormap.LatLng;
import com.kakao.vectormap.MapLifeCycleCallback;
import com.kakao.vectormap.MapType;
import com.kakao.vectormap.MapView;
import com.kakao.vectormap.camera.CameraAnimation;
import com.kakao.vectormap.camera.CameraUpdateFactory;
import com.kakao.vectormap.label.LabelLayer;
import com.kakao.vectormap.label.LabelOptions;
import com.kakao.vectormap.label.LabelStyle;
import com.kakao.vectormap.label.LabelStyles;
import com.kakao.vectormap.label.LabelTextBuilder;
import com.kakao.vectormap.route.RouteLine;
import com.kakao.vectormap.route.RouteLineLayer;
import com.kakao.vectormap.route.RouteLineManager;
import com.kakao.vectormap.route.RouteLineOptions;
import com.kakao.vectormap.route.RouteLineSegment;
import com.kakao.vectormap.route.RouteLineStyle;
import com.kakao.vectormap.route.RouteLineStyles;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {
    // UI 요소들을 위한 멤버 변수 선언
    MapView mapView;
    KakaoMap kakaoMap;
    SwitchCompat mapSwitch;
    SwitchCompat tkSwitch;
    LocationManager locationManager;
    LocationListener locationListener;
    LabelLayer locatLabelLayer; // 현재 위치 마커를 표시할 레이어
    LabelLayer searchLabelLayer; // 검색 결과 마커를 표시할 레이어
    EditText searchInput;
    Button searchButton;
    RouteLineManager routeLineManager; // 지도에 경로선을 그리는 관리자
    LinearLayout routeSummaryPanel;  // 경로 요약 정보가 표시될 패널
    FrameLayout routeScrollView; // 경로 요약 패널을 담고 있는 전체 레이아웃
    ImageButton closeRouteButton; // 경로 요약 패널을 닫는 버튼
    ProgressBar loadingIndicator; // 로딩 중임을 알려주는 아이콘

    // 위치 권한 요청 코드
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1000;
    private double currentLat = 0.0;
    private double currentLon = 0.0;
    private int hours = 0;
    private int minutes = 0;
    private String endPName = null;
    private String startPName = null;
    private int totalFare = 0;
    private int totalTime = 0;
    private String selectedDateTime = null; // 사용자가 선택한 도착 희망 시간 (형식: yyyymmddhhmm)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // XML 레이아웃의 UI 요소들과 자바 변수를 연결
        mapView = findViewById(R.id.map_view);
        mapSwitch = findViewById(R.id.changeView);
        tkSwitch = findViewById(R.id.trakingView);
        searchInput = findViewById(R.id.searchEditText);
        searchButton = findViewById(R.id.searchButton);
        routeSummaryPanel = findViewById(R.id.routeSummaryPanel);
        routeScrollView = findViewById(R.id.routeScrollView);
        Button openCalendarButton = findViewById(R.id.openCalendarButton);
        closeRouteButton = findViewById(R.id.closeRouteButton);
        loadingIndicator = findViewById(R.id.loadingIndicator);

        Button timeButton = findViewById(R.id.timeButton);
        // '시간 선택' 버튼 클릭 시 날짜 및 시간 선택 팝업을 띄움
        timeButton.setOnClickListener(v -> showDateTimePicker());

        // 시스템 서비스로부터 위치 관리자(LocationManager)를 가져옴
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        // 카카오맵 SDK 시작
        mapView.start(new MapLifeCycleCallback() {
            @Override // 맵이 소멸될 때의 콜백
            public void onMapDestroy() {
                Log.d("KakaoMap", "onMapDestroy : ");
            }
            @Override // 맵 로딩에 실패했을 때의 콜백
            public void onMapError(Exception e) {
                Log.e("KakaoMap", "onMapError : ", e);
            }
        }, new KakaoMapReadyCallback() {
            @Override // 맵 로딩이 성공적으로 완료되었을 때의 콜백
            public void onMapReady(@NonNull KakaoMap map) {
                kakaoMap = map; // 전역 변수에 카카오맵 객체 저장
                // 마커 및 경로선을 그리기 위한 관리자 초기화
                searchLabelLayer = kakaoMap.getLabelManager().getLayer();
                locatLabelLayer = kakaoMap.getLabelManager().getLayer();
                routeLineManager = kakaoMap.getRouteLineManager();

                // 위치 권한이 있는지 확인
                if (ActivityCompat.checkSelfPermission(MainActivity.this, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    Log.i("trking", "Call");
                    tkSwitch.setChecked(true); // 권한이 있으면 위치 추적 스위치를 켬
                    startLocationUpdates(); // 위치 업데이트 시작
                } else {
                    // 권한이 없으면 사용자에게 권한 요청
                    ActivityCompat.requestPermissions(MainActivity.this, new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
                }

                // 위치 추적 스위치의 상태가 변경될 때의 리스너
                tkSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){
                    @Override
                    public void onCheckedChanged(CompoundButton buttonview, boolean isChecked){
                        if(isChecked){ // 스위치가 켜졌을 때
                            if (ActivityCompat.checkSelfPermission(MainActivity.this, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                Log.i("trking", "Call");
                                startLocationUpdates(); // 위치 업데이트 시작 (권한 체크 포함)
                            } else {
                                // 권한 요청
                                ActivityCompat.requestPermissions(MainActivity.this, new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
                            }
                        } else { // 스위치가 꺼졌을 때
                            stopLocationUpdates(); // 위치 업데이트 중지
                        }
                    }
                });
            }
        });

        // '검색' 버튼 클릭 리스너
        searchButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String keyword = searchInput.getText().toString(); // 검색어 가져오기
                if (!keyword.isEmpty()) { // 검색어가 비어있지 않으면
                    tkSwitch.setChecked(false); // 검색 시 위치 추적은 자동으로 끔
                    stopLocationUpdates(); // 위치 업데이트 중지
                    searchLocation(keyword); // 장소 검색 시작
                } else {
                    Toast.makeText(MainActivity.this, "검색어를 입력하세요", Toast.LENGTH_SHORT).show();
                }
            }
        });

        // '위성 지도' 스위치 상태 변경 리스너
        mapSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){
            @Override
            public void onCheckedChanged(CompoundButton buttonview, boolean isChecked){
                if(isChecked){ // 켜지면
                    kakaoMap.changeMapType(MapType.SKYVIEW); // 위성 지도로 변경
                } else { // 꺼지면
                    kakaoMap.changeMapType(MapType.NORMAL); // 일반 지도로 변경
                }
            }
        });

        // '일정 보기' 버튼 클릭 리스너
        openCalendarButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // CalendarActivity로 화면 전환
                Intent intent = new Intent(MainActivity.this, CalendarActivity.class);
                startActivity(intent);
            }
        });

        // 시스템 UI(상태바 등)에 의해 화면이 가려지지 않도록 패딩 설정
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 경로 요약 패널의 'X' 버튼 클릭 리스너
        closeRouteButton.setOnClickListener(v -> {
            // 1. 패널을 보이지 않게 처리
            routeScrollView.setVisibility(View.GONE); // 패널 숨기기

            // 2. 지도 위에 그려진 경로선과 마커들을 모두 삭제
            if (currentRouteLine != null) {
                currentRouteLine.remove();
            }
            if (locatLabelLayer != null) {
                locatLabelLayer.removeAll();
            }
            if (searchLabelLayer != null) {
                searchLabelLayer.removeAll();
            }
        });
    }

    // 위치 정보 업데이트를 시작하는 메소드
    private void startLocationUpdates() {
        locationListener = new LocationListener() {
            @Override // 위치가 변경될 때마다 호출됨
            public void onLocationChanged(@NonNull Location location) {
                Log.i("MyApp", "onLocationChanged() called");

                // 현재 위도와 경도를 전역 변수에 저장
                double lat = location.getLatitude();
                double lon = location.getLongitude();

                currentLat = lat;
                currentLon = lon;

                Log.i("Location", "lat: " + lat + ", lon: " + lon);

                if (kakaoMap != null) {
                    LatLng currentLocation = LatLng.from(lat, lon);

                    // 현재 위치에 파란 원 모양의 마커를 표시
                    LabelStyles styles = kakaoMap.getLabelManager().addLabelStyles(LabelStyles.from(LabelStyle.from(R.drawable.bluecircle)));
                    LabelOptions options = LabelOptions.from(currentLocation).setStyles(styles);

                    locatLabelLayer.addLabel(options);

                    // 지도의 중심을 현재 위치로 부드럽게 이동
                    kakaoMap.moveCamera(CameraUpdateFactory.newCenterPosition(currentLocation),CameraAnimation.from(300,true,true));

                    // 이전 마커를 지우고 새로 그림 (깜빡임 효과로 현재 위치 표시)
                    locatLabelLayer.removeAll();
                    locatLabelLayer.addLabel(options);
                }
            }
        };

        try { // GPS와 네트워크를 통해 위치 정보 요청 (2초마다, 5미터 이상 이동 시)
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 5, locationListener);
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 5, locationListener); // 보조 위치 제공자
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    // 위치 정보 업데이트를 중지하는 메소드
    private void stopLocationUpdates() {
        if (locationListener != null) {
            locationManager.removeUpdates(locationListener);
            Log.i("MyApp", "Tracking stopped");
        }
    }

    // 사용자에게 권한 요청 후 그 결과를 처리하는 메소드
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates(); // 권한을 허용하면 위치 업데이트 시작
        } else {
            Toast.makeText(this, "위치 권한이 필요합니다.", Toast.LENGTH_SHORT).show();
        }
    }

    // 입력된 키워드로 장소를 검색하는 메소드
    private void searchLocation(String query) {
        OkHttpClient client = new OkHttpClient();

        String url = "https://dapi.kakao.com/v2/local/search/keyword.json?query="
                + Uri.encode(query)
                + "&x=" + currentLon
                + "&y=" + currentLat;

        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "KakaoAK REST API KEY") //TODO: API Key from BuildConfig
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "검색 실패", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String responseBody = response.body().string();
                        JSONObject json = new JSONObject(responseBody);
                        JSONArray documents = json.getJSONArray("documents");

                        if (documents.length() > 0) {
                            searchLabelLayer.removeAll();
                            ArrayList<PlaceItem> placeList = new ArrayList<>();
                            ArrayList<PlaceItem> placeList3Over = new ArrayList<>();

                            for (int i = 0; i < documents.length(); i++) {
                                JSONObject address = documents.getJSONObject(i);
                                String name = address.getString("place_name");
                                double x = address.getDouble("x"); // 경도
                                double y = address.getDouble("y"); // 위도

                                double distance = calculateDistance(currentLat, currentLon, y, x);

                                if (distance <= 3.0) {
                                    placeList.add(new PlaceItem(name, x, y, distance));
                                } else {
                                    placeList3Over.add(new PlaceItem(name, x, y, distance));
                                }
                            }
                            placeList.sort((a, b) -> Double.compare(a.getDistance(), b.getDistance()));

                            runOnUiThread(() -> {
                                if (!placeList.isEmpty()) {
                                    showPlaceSelectionDialog(placeList);
                                } else if (!placeList3Over.isEmpty()) {
                                    showPlaceSelectionDialog(placeList3Over);
                                } else {
                                    Toast.makeText(MainActivity.this, "주변에 검색 결과가 없습니다.", Toast.LENGTH_SHORT).show();
                                }
                            });

                        } else {
                            runOnUiThread(() -> Toast.makeText(MainActivity.this, "검색결과가 없습니다.", Toast.LENGTH_SHORT).show());
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                }
            }
        });
    }

    // 검색된 장소 목록을 팝업으로 보여주는 메소드
    private void showPlaceSelectionDialog(ArrayList<PlaceItem> placeList) {
        String[] namesWithDistances = new String[placeList.size()];
        for(int i = 0; i < placeList.size(); i++) {
            PlaceItem place = placeList.get(i);
            if(place.getDistance() < 1.0) {
                namesWithDistances[i] = place.getName() + " (" + String.format(Locale.getDefault(), "%.0f", place.getDistance() * 1000) + " m)";
            } else {
                namesWithDistances[i] = place.getName() + " (" + String.format(Locale.getDefault(), "%.2f", place.getDistance()) + " km)";
            }
        }

        new AlertDialog.Builder(MainActivity.this)
                .setTitle("검색 결과 선택")
                .setItems(namesWithDistances, (dialog, which) -> {
                    PlaceItem selected = placeList.get(which);
                    endPName = selected.getName();
                    LatLng location = LatLng.from(selected.gety(), selected.getx());

                    if(kakaoMap != null) {
                        searchLabelLayer.removeAll();
                        locatLabelLayer.removeAll();

                        LabelStyles endStyles = kakaoMap.getLabelManager().addLabelStyles(LabelStyles.from(LabelStyle.from(R.drawable.end)));
                        LabelOptions endOptions = LabelOptions.from(location)
                                .setTexts(new LabelTextBuilder().setTexts(selected.getName()))
                                .setStyles(endStyles);
                        searchLabelLayer.addLabel(endOptions);

                        LatLng startLocation = LatLng.from(currentLat, currentLon);
                        LabelStyles startStyles = kakaoMap.getLabelManager().addLabelStyles(LabelStyles.from(LabelStyle.from(R.drawable.start)));
                        LabelOptions startOptions = LabelOptions.from(startLocation).setStyles(startStyles);
                        locatLabelLayer.addLabel(startOptions);

                        kakaoMap.moveCamera(CameraUpdateFactory.newCenterPosition(location), CameraAnimation.from(300, true, true));

                        updateStartPointNameFromLocation(currentLat, currentLon, selected.gety(), selected.getx());
                    }
                }).setNegativeButton("취소", null).show();
    }

    // 두 지점 간의 거리를 계산하는 메소드 (단위: km)
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371; // 지구 반지름 (km)

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return R * c; // 거리 (km)
    }

    // 대중교통 경로를 검색하는 메소드
    private void searchTransitRoute(double startX, double startY, double endX, double endY) {
        loadingIndicator.setVisibility(View.VISIBLE);
        OkHttpClient client = new OkHttpClient();

        String url = "https://apis.openapi.sk.com/transit/routes";
        JSONObject jsonBody = new JSONObject();

        try {
            jsonBody.put("startX", String.valueOf(startX));
            jsonBody.put("startY", String.valueOf(startY));
            jsonBody.put("endX", String.valueOf(endX));
            jsonBody.put("endY", String.valueOf(endY));
            jsonBody.put("lang", 0);
            jsonBody.put("format", "json");
            if(selectedDateTime != null) {
                jsonBody.put("searchDttm", selectedDateTime);
                jsonBody.put("searchType", "arrival");
                Log.d("searchDttm", "Arrival Time Search: " + selectedDateTime);
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }

        RequestBody body = RequestBody.create(
                jsonBody.toString(),
                MediaType.get("application/json; charset=utf-8")
        );

        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .addHeader("Content-Type", "application/json")
                .addHeader("appKey","Your App Key") //TODO: API Key from BuildConfig
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e("TMap", "Transit API 호출 실패", e);
                loadingIndicator.setVisibility(View.GONE);
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "경로 탐색에 실패했습니다.", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (!response.isSuccessful()) {
                    Log.e("TMap", "API Error. Code: " + response.code() + ", Message: " + response.body().string());
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "경로를 찾을 수 없습니다.", Toast.LENGTH_SHORT).show());
                    return;
                }

                String responseData = response.body().string();
                Log.d("TMap", "Transit API 응답: " + responseData);

                try {
                    JSONObject json = new JSONObject(responseData);
                    if (json.has("error")) {
                        String errorMessage = json.getJSONObject("error").getString("message");
                        runOnUiThread(() -> Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show());
                        return;
                    }

                    JSONObject metaData = json.getJSONObject("metaData");
                    JSONObject plan = metaData.getJSONObject("plan");
                    JSONArray itineraries = plan.getJSONArray("itineraries");

                    if (itineraries.length() == 0) {
                        runOnUiThread(() -> Toast.makeText(MainActivity.this, "추천 경로가 없습니다.", Toast.LENGTH_SHORT).show());
                        return;
                    }

                    JSONObject bestItinerary = null;
                    double bestScore = Double.MAX_VALUE;

                    for (int i = 0; i < itineraries.length(); i++) {
                        JSONObject itinerary = itineraries.getJSONObject(i);
                        int tempTotalTime = itinerary.getInt("totalTime");

                        int tempTotalFare = 0;
                        JSONObject fareObj = itinerary.optJSONObject("fare");
                        if (fareObj != null) {
                            JSONObject regularFare = fareObj.optJSONObject("regular");
                            if (regularFare != null) {
                                tempTotalFare = regularFare.optInt("totalFare", 0);
                            }
                        }

                        int transferCount = itinerary.getJSONArray("legs").length() - 1;
                        double score = tempTotalTime * 1.0 + tempTotalFare * 0.3 + transferCount * 5.0;

                        if (score < bestScore) {
                            bestScore = score;
                            bestItinerary = itinerary;
                        }
                    }

                    if (bestItinerary == null) return;

                    final JSONObject finalBestItinerary = bestItinerary;
                    JSONArray legs = finalBestItinerary.getJSONArray("legs");
                    List<RouteLineSegment> segments = new ArrayList<>();

                    for (int j = 0; j < legs.length(); j++) {
                        JSONObject leg = legs.getJSONObject(j);
                        String mode = leg.getString("mode");

                        if (leg.has("passShape")) {
                            JSONObject passShape = leg.getJSONObject("passShape");
                            String[] pointPairs = passShape.getString("linestring").split(" ");
                            List<LatLng> segmentPoints = new ArrayList<>();

                            for (String pair : pointPairs) {
                                String[] lngLat = pair.split(",");
                                double lon = Double.parseDouble(lngLat[0]);
                                double lat = Double.parseDouble(lngLat[1]);
                                segmentPoints.add(LatLng.from(lat, lon));
                            }

                            int color;
                            int width;
                            if ("WALK".equals(mode)) {
                                color = Color.DKGRAY;
                                width = 6;
                            } else if ("BUS".equals(mode)) {
                                color = Color.BLUE;
                                width = 12;
                            } else if ("SUBWAY".equals(mode)) {
                                color = Color.GREEN;
                                width = 12;
                            } else {
                                color = Color.GRAY;
                                width = 8;
                            }

                            RouteLineStyle style = RouteLineStyle.from(width, color);
                            RouteLineStyles styles = RouteLineStyles.from(style);
                            RouteLineSegment segment = RouteLineSegment.from(segmentPoints).setStyles(styles);
                            segments.add(segment);
                        }
                    }

                    // --- UI 렌더링 코드 ---
                    runOnUiThread(() -> {
                        loadingIndicator.setVisibility(View.GONE);
                        drawRouteSegmentsOnMap(segments);

                        routeSummaryPanel.removeAllViews();
                        routeScrollView.setVisibility(View.VISIBLE);

                        try {
                            // 1. API 응답에서 필요한 데이터 먼저 파싱
                            totalTime = finalBestItinerary.getInt("totalTime");
                            JSONObject fareObj = finalBestItinerary.optJSONObject("fare");
                            totalFare = 0;
                            if (fareObj != null) {
                                JSONObject regularFare = fareObj.optJSONObject("regular");
                                if (regularFare != null) {
                                    totalFare = regularFare.optInt("totalFare", 0);
                                }
                            }
                            hours = (totalTime / 60) / 60;
                            minutes = (totalTime / 60) % 60;

                            // 2. 시간 계산 로직
                            String formattedDepartureTime = "";
                            String formattedArrivalTime = "";
                            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.KOREA);

                            if (selectedDateTime != null && selectedDateTime.length() == 12) {
                                // CASE 1: 사용자가 도착 시간을 지정한 경우
                                try {
                                    SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmm", Locale.KOREA);
                                    Date arrivalTimeDate = sdf.parse(selectedDateTime);

                                    formattedArrivalTime = timeFormat.format(arrivalTimeDate);

                                    Calendar calendar = Calendar.getInstance();
                                    calendar.setTime(arrivalTimeDate);
                                    calendar.add(Calendar.SECOND, -totalTime);
                                    formattedDepartureTime = timeFormat.format(calendar.getTime());

                                } catch (Exception e) {
                                    formattedDepartureTime = "계산 오류";
                                    formattedArrivalTime = "계산 오류";
                                }
                            } else {
                                // CASE 2: 사용자가 시간을 지정하지 않은 경우 (현재 시간 기준 출발)
                                Calendar calendar = Calendar.getInstance();
                                formattedDepartureTime = timeFormat.format(calendar.getTime());

                                calendar.add(Calendar.SECOND, totalTime);
                                formattedArrivalTime = timeFormat.format(calendar.getTime());
                            }

                            // 3. 요약 정보 TextView 생성
                            TextView timeView = new TextView(MainActivity.this);
                            String summary;
                            if (selectedDateTime != null) {
                                summary = String.format(Locale.getDefault(), "출발 %s → 도착 %s (소요 %d시간 %d분)\n요금 %,d원",
                                        formattedDepartureTime, formattedArrivalTime, hours, minutes, totalFare);
                            } else {
                                summary = String.format(Locale.getDefault(), "예상 소요 시간: %d시간 %d분 | 도착 예정: %s | 요금: %,d원",
                                        hours, minutes, formattedArrivalTime, totalFare);
                            }

                            timeView.setText(summary);
                            timeView.setTextSize(16);
                            timeView.setTypeface(null, Typeface.BOLD);
                            timeView.setTextColor(Color.BLACK);
                            timeView.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(16));
                            routeSummaryPanel.addView(timeView);

                            // 4. 타임라인 UI 생성 (출발점)
                            LinearLayout startRow = createTimelineRow(R.drawable.start, null, null, -1, true, false);
                            routeSummaryPanel.addView(startRow);

                            // 5. 구간별 타임라인 UI 생성
                            JSONArray finalLegs = finalBestItinerary.getJSONArray("legs");
                            for (int j = 0; j < finalLegs.length(); j++) {
                                JSONObject leg = finalLegs.getJSONObject(j);
                                String mode = leg.getString("mode");

                                String startName = leg.getJSONObject("start").optString("name", "");
                                String endName = leg.getJSONObject("end").optString("name", "");
                                String routeName = leg.optString("route", "");

//                                int sectionTime = leg.getInt("sectionTime") / 60; // 분 단위

                                int sectionTimeInSeconds = leg.getInt("sectionTime");
                                int sectionMinutes = sectionTimeInSeconds / 60;
                                if (sectionMinutes == 0 && sectionTimeInSeconds > 0) {
                                    sectionMinutes = 1; // 0분 대신 1분으로 표시
                                }

                                String infoText = String.format(Locale.getDefault(),"%s → %s (%d분)", startName, endName, sectionMinutes);
                                String detailText = "";
                                int iconResId;
                                int lineColor;

                                switch (mode) {
                                    case "WALK":
                                        iconResId = R.drawable.ic_walk;
                                        lineColor = Color.DKGRAY;
                                        break;
                                    case "BUS":
                                        iconResId = R.drawable.ic_bus;
                                        lineColor = Color.BLUE;
                                        detailText = routeName + " 버스";
                                        break;
                                    case "SUBWAY":
                                        iconResId = R.drawable.ic_subway;
                                        lineColor = Color.GREEN;
                                        detailText = routeName + " 지하철";
                                        break;
                                    default:
                                        iconResId = R.drawable.ic_walk; // 기본값
                                        lineColor = Color.GRAY;
                                        break;
                                }

                                LinearLayout sectionRow = createTimelineRow(iconResId, infoText, detailText, lineColor, false, false);
                                routeSummaryPanel.addView(sectionRow);
                            }

                            // 6. 타임라인 UI 생성 (도착점)
                            LinearLayout endRow = createTimelineRow(R.drawable.end, null, null, -1, false, true);
                            routeSummaryPanel.addView(endRow);

                            // 7. 일정에 추가 버튼
                            Button saveToCalendarButton = new Button(MainActivity.this);
                            saveToCalendarButton.setText("일정에 추가");
                            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            buttonParams.setMargins(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));
                            saveToCalendarButton.setLayoutParams(buttonParams);

                            String departureTime = formattedDepartureTime;
                            String arrivalTime = formattedArrivalTime;

                            saveToCalendarButton.setOnClickListener(view -> {
                                String selectedDate = "";

                                if (selectedDateTime != null && selectedDateTime.length() == 12) {
                                    try {
                                        SimpleDateFormat inputFormat = new SimpleDateFormat("yyyyMMddHHmm", Locale.KOREA);
                                        SimpleDateFormat dateOnlyFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA);
                                        Date parsedDate = inputFormat.parse(selectedDateTime);
                                        selectedDate = dateOnlyFormat.format(parsedDate);
                                    } catch (Exception e) {
                                        selectedDate = "날짜 오류";
                                    }
                                } else {
                                    // 시간이 지정되지 않았을 경우 오늘 날짜를 사용합니다.
                                    selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(new Date());
                                }

                                Intent intent = new Intent(MainActivity.this, CalendarActivity.class);
                                intent.putExtra("departure", startPName);
                                intent.putExtra("arrival", endPName);
                                intent.putExtra("duration", String.format(Locale.getDefault(), "%d시간 %d분", hours, minutes));
                                intent.putExtra("fare", String.format(Locale.getDefault(), "%,d원", totalFare));
                                intent.putExtra("eventDate", selectedDate);
                                intent.putExtra("departureTime", departureTime);
                                intent.putExtra("arrivalTime", arrivalTime);

                                Log.d("IntentTest", "Date: " + selectedDate + ", DeptTime: " + departureTime + ", ArrTime: " + arrivalTime);

                                startActivity(intent);
                            });
                            routeSummaryPanel.addView(saveToCalendarButton);

                        } catch (JSONException e) {
                            Log.e("RouteSummary", "JSON 파싱 또는 UI 렌더링 중 오류 발생", e);
                            e.printStackTrace();
                        }
                    });
                    // --- [END] 수정된 UI 렌더링 코드 ---

                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }
        });
    }

    // 타임라인 행 생성을 위한 헬퍼 메소드
    private LinearLayout createTimelineRow(int iconResId, String info, String detail, int lineColor, boolean isStart, boolean isEnd) {
        // 전체 행 컨테이너
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(16), 0, dpToPx(16), 0);

        // 왼쪽: 아이콘과 선
        LinearLayout leftColumn = new LinearLayout(this);
        leftColumn.setOrientation(LinearLayout.VERTICAL);
        leftColumn.setGravity(Gravity.CENTER_HORIZONTAL);
        leftColumn.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(40), LinearLayout.LayoutParams.WRAP_CONTENT));

        // 위쪽 선
        View topLine = new View(this);
        LinearLayout.LayoutParams topLineParams = new LinearLayout.LayoutParams(dpToPx(4), dpToPx(16));
        topLine.setLayoutParams(topLineParams);
        if (!isStart) {
            topLine.setBackgroundColor(lineColor != -1 ? lineColor : Color.LTGRAY);
        }

        // 아이콘
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResId);
        int iconSize = isStart || isEnd ? dpToPx(32) : dpToPx(24);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSize, iconSize);
        icon.setLayoutParams(iconParams);

        // 아래쪽 선
        View bottomLine = new View(this);
        LinearLayout.LayoutParams bottomLineParams = new LinearLayout.LayoutParams(dpToPx(4), dpToPx(16));
        bottomLine.setLayoutParams(bottomLineParams);
        if (!isEnd) {
            bottomLine.setBackgroundColor(lineColor != -1 ? lineColor : Color.LTGRAY);
        }

        if (!isStart) leftColumn.addView(topLine);
        leftColumn.addView(icon);
        if (!isEnd) leftColumn.addView(bottomLine);


        // 오른쪽: 텍스트 정보
        LinearLayout rightColumn = new LinearLayout(this);
        rightColumn.setOrientation(LinearLayout.VERTICAL);
        rightColumn.setPadding(dpToPx(16), dpToPx(8), 0, dpToPx(8));

        if (info != null) {
            TextView infoText = new TextView(this);
            infoText.setText(info);
            infoText.setTextSize(14);
            infoText.setTextColor(Color.DKGRAY);
            rightColumn.addView(infoText);
        }

        if (detail != null && !detail.isEmpty()) {
            TextView detailText = new TextView(this);
            detailText.setText(detail);
            detailText.setTextSize(16);
            detailText.setTypeface(null, Typeface.BOLD);
            detailText.setTextColor(Color.parseColor("#333333"));
            rightColumn.addView(detailText);
        }

        if (isStart) {
            TextView startText = new TextView(this);
            startText.setText(startPName != null ? startPName : "출발지");
            startText.setTextSize(18);
            startText.setTypeface(null, Typeface.BOLD);
            rightColumn.addView(startText);
        }

        if (isEnd) {
            TextView endText = new TextView(this);
            endText.setText(endPName != null ? endPName : "도착지");
            endText.setTextSize(18);
            endText.setTypeface(null, Typeface.BOLD);
            rightColumn.addView(endText);
        }

        row.addView(leftColumn);
        row.addView(rightColumn);
        return row;
    }

    // 좌표를 주소명으로 변환하는 메소드
    private void updateStartPointNameFromLocation(double startY, double startX, double endY, double endX) {
        OkHttpClient client = new OkHttpClient();

        String url = "https://dapi.kakao.com/v2/local/geo/coord2address.json" +
                "?x=" + startX + "&y=" + startY;

        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "KakaoAK REST API KEY") // API 키는 안전하게 보관하세요.
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                startPName = "주소 조회 실패";
                // 주소 조회를 실패해도 경로 탐색은 시도합니다.
                searchTransitRoute(startX, startY, endX, endY);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String responseBody = response.body().string();
                        JSONObject json = new JSONObject(responseBody);
                        JSONArray documents = json.getJSONArray("documents");

                        if (documents.length() > 0) {
                            JSONObject document = documents.getJSONObject(0);
                            if (document.optJSONObject("road_address") != null) {
                                startPName = document.getJSONObject("road_address").getString("address_name");
                            } else if (document.optJSONObject("address") != null){
                                startPName = document.getJSONObject("address").getString("address_name");
                            } else {
                                startPName = "출발지";
                            }
                        } else {
                            startPName = "주소 정보 없음";
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                        startPName = "주소 변환 오류";
                    }
                } else {
                    startPName = "주소 조회 오류";
                }
                Log.d("KakaoAddress", "출발지 주소: " + startPName);

                // 주소 변환이 완료된 후, 경로 탐색을 시작합니다.
                searchTransitRoute(startX, startY, endX, endY);
            }
        });
    }

    private RouteLine currentRouteLine;

    // 지도에 경로선을 그리는 메소드
    private void drawRouteSegmentsOnMap(List<RouteLineSegment> segments) {
        if (kakaoMap == null || segments.isEmpty()) return;

        RouteLineLayer layer = routeLineManager.getLayer();
        if (layer == null) {
            layer = routeLineManager.addLayer();
            if (layer == null) return;
        }

        if (currentRouteLine != null) {
            currentRouteLine.remove();
        }

        RouteLineOptions options = RouteLineOptions.from(segments);
        currentRouteLine = layer.addRouteLine(options);
        if (currentRouteLine != null) {
            currentRouteLine.show();
        }
    }

    // DP 단위를 픽셀 단위로 변환하는 헬퍼 메소드
    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    // 날짜와 시간을 선택하는 팝업을 띄우는 메소드
    private void showDateTimePicker() {
        Calendar calendar = Calendar.getInstance();

        DatePickerDialog datePicker = new DatePickerDialog(this, (view, year, month, day) -> {
            // 월은 0부터 시작하므로 +1
            final int fixedMonth = month + 1;

            TimePickerDialog timePicker = new TimePickerDialog( new ContextThemeWrapper(MainActivity.this, android.R.style.Theme_Holo_Light_Dialog), (timeView, hour, minute) -> {
                selectedDateTime = String.format(Locale.KOREA, "%04d%02d%02d%02d%02d", year, fixedMonth, day, hour, minute);
                Toast.makeText(MainActivity.this, "도착 희망 시간: " + selectedDateTime, Toast.LENGTH_SHORT).show();
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false);
            timePicker.show();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));

        datePicker.show();
    }
}