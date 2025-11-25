package com.example.startup_project;

// 필요한 안드로이드 및 외부 라이브러리 클래스들을 가져옵니다.
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.jakewharton.threetenabp.AndroidThreeTen;
import com.prolificinteractive.materialcalendarview.CalendarDay;
import com.prolificinteractive.materialcalendarview.MaterialCalendarView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.Manifest;

public class CalendarActivity extends AppCompatActivity {
    // UI 요소들을 위한 멤버 변수 선언
    private MaterialCalendarView calendarView;
    private EditText eventInput;
    private Button addEventButton;
    private TextView emptyText;

    // 데이터 관리를 위한 변수
    private String selectedDate; // 현재 선택된 날짜 (형식: "yyyy-MM-dd")
    private ScheduleDao scheduleDao; // 데이터베이스 작업을 위한 DAO
    private RecyclerView routeRecyclerView, memoRecyclerView; // 경로와 메모를 표시할 두 개의 리스트 뷰
    private List<Schedule> routeList = new ArrayList<>(); // 경로 일정 데이터를 담을 리스트
    private List<Schedule> memoList = new ArrayList<>(); // 메모 일정 데이터를 담을 리스트
    private ScheduleAdapter routeAdapter, memoAdapter; // 각 리스트 뷰를 위한 어댑터
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 101; // 알림 권한 요청 코드

    // 알림 시간 선택 옵션을 위한 배열
    private final CharSequence[] notificationOptions = {"10분 전", "30분 전", "1시간 전", "정시"};
    private final int[] notificationMinutes = {10, 30, 60, 0};

    // 백그라운드 작업을 위한 ExecutorService와 UI 작업을 위한 Handler
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidThreeTen.init(this);
        setContentView(R.layout.activity_calendar);

        // 1. 뷰 및 DB 객체들을 초기화하는 작업 수행
        initViews();
        initDatabase();
        initRecyclerViews();

        // 2. 액티비티가 시작될 때의 날짜를 설정하고, UI 요소들의 리스너를 설정
        setupInitialDate();
        setupListeners();

        // 3. MainActivity로부터 받은 데이터가 있는지 처리하고, 최종적으로 UI를 업데이트
        processIntentData();

        // 4. 알림 권한이 있는지 확인하고, 없으면 요청
        checkAndRequestNotificationPermission();
    }

    // XML에 정의된 뷰들을 자바 코드의 변수와 연결하는 메소드
    private void initViews() {
        calendarView = findViewById(R.id.calendarView);
        eventInput = findViewById(R.id.eventInput);
        addEventButton = findViewById(R.id.addEventButton);
        emptyText = findViewById(R.id.emptyText);
    }

    // 데이터베이스 인스턴스와 DAO를 가져오는 메소드
    private void initDatabase() {
        scheduleDao = ScheduleDatabase.getInstance(this).scheduleDao();
    }

    // 경로와 메모를 표시할 두 개의 RecyclerView를 초기화하는 메소드
    private void initRecyclerViews() {
        routeRecyclerView = findViewById(R.id.routeRecyclerView);
        memoRecyclerView = findViewById(R.id.memoRecyclerView);

        routeRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        memoRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        // 각 리스트와 어댑터를 연결
        routeAdapter = new ScheduleAdapter(routeList);
        memoAdapter = new ScheduleAdapter(memoList);

        routeRecyclerView.setAdapter(routeAdapter);
        memoRecyclerView.setAdapter(memoAdapter);
    }

    // 액티비티 시작 시 날짜를 설정하는 메소드
    private void setupInitialDate() {
        // MainActivity로부터 전달받은 날짜가 있는지 확인
        String dateFromIntent = getIntent().getStringExtra("eventDate");
        if (dateFromIntent != null && !dateFromIntent.isEmpty()) {
            selectedDate = dateFromIntent;
            try {
                // 전달받은 날짜(예: "2025-06-21")를 년, 월, 일로 분리
                String[] parts = selectedDate.split("-");
                int year = Integer.parseInt(parts[0]);
                int month = Integer.parseInt(parts[1]);
                int day = Integer.parseInt(parts[2]);

                // CalendarDay 객체로 만들어 달력의 선택 및 포커스를 해당 날짜로 이동
                CalendarDay focusDate = CalendarDay.from(year, month, day);
                calendarView.setSelectedDate(focusDate);
                calendarView.setCurrentDate(focusDate);
            } catch (Exception e) {
                e.printStackTrace();
                setDefaultDate(); // 파싱 실패 시 오늘 날짜로 설정
            }
        } else {
            setDefaultDate(); // 전달받은 날짜가 없으면 오늘 날짜로 설정
        }
    }

    // 날짜를 오늘로 기본 설정하는 메소드
    private void setDefaultDate() {
        CalendarDay today = CalendarDay.today();
        calendarView.setSelectedDate(today);

        // "yyyy-MM-dd" 형식의 문자열로 selectedDate 변수 업데이트
        selectedDate = String.format(Locale.KOREA, "%04d-%02d-%02d",
                today.getYear(), today.getMonth(), today.getDay());
    }

    // 각종 UI 요소들의 클릭 리스너를 설정하는 메소드
    private void setupListeners() {
        // 달력에서 다른 날짜를 선택했을 때의 리스너
        calendarView.setOnDateChangedListener((widget, date, selected) -> {
            selectedDate = String.format(Locale.KOREA, "%04d-%02d-%02d", date.getYear(), date.getMonth(), date.getDay());
            updateScheduleList(); // 해당 날짜의 일정 목록을 새로고침
        });

        // '일정 추가' 버튼을 눌렀을 때의 리스너
        addEventButton.setOnClickListener(v -> showAddScheduleDialog());

        // RecyclerView의 아이템을 길게 눌렀을 때의 리스너
        routeAdapter.setOnItemLongClickListener(this::showDeleteDialog);
        memoAdapter.setOnItemLongClickListener(this::showDeleteDialog);
    }

    // MainActivity로부터 전달받은 인텐트 데이터를 처리하는 메소드
    private void processIntentData() {
        String departure = getIntent().getStringExtra("departure");
        String arrival = getIntent().getStringExtra("arrival");

        // 출발지와 도착지 정보가 모두 있을 경우 (경로 일정)
        if (departure != null && arrival != null) {
            String duration = getIntent().getStringExtra("duration");
            String fare = getIntent().getStringExtra("fare");
            String departureTime = getIntent().getStringExtra("departureTime"); // "HH:mm"
            String arrivalTime = getIntent().getStringExtra("arrivalTime");

            // 화면에 표시될 내용 생성
            String autoScheduleContent = String.format(Locale.KOREA,
                    "[%s] %s 출발\n[%s] %s 도착\n(소요: %s, 요금: %s)",
                    departureTime, departure, arrivalTime, arrival, duration, fare);

            // 백그라운드 스레드에서 DB 작업 수행
            databaseExecutor.execute(() -> {
                int defaultNotificationTime = 30; // 경로 일정은 기본 30분 전 알림
                Schedule schedule = new Schedule(selectedDate, departureTime, autoScheduleContent, "route", defaultNotificationTime);
                long id = scheduleDao.insert(schedule); // DB에 저장하고 새로 생성된 id를 반환받음
                schedule.id = (int) id; // 반환받은 id를 schedule 객체에 다시 저장 (알림 식별용)

                // 메인 스레드에서 UI 업데이트 및 알림 설정
                mainHandler.post(() -> {
                    updateUI();
                    scheduleNotification(schedule);
                });
            });
        } else {
            // 전달받은 정보가 없으면 UI만 업데이트
            updateUI();
        }
    }

    // 메모를 추가하는 커스텀 다이얼로그를 보여주는 메소드
    private void showAddScheduleDialog() {
        final String eventContent = eventInput.getText().toString().trim();
        if (eventContent.isEmpty()) {
            Toast.makeText(this, "메모 내용을 입력해주세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        // 1. 커스텀 레이아웃(dialog_add_schedule.xml)을 메모리에 로드
        View customView = getLayoutInflater().inflate(R.layout.dialog_add_schedule, null);
        TimePicker timePicker = customView.findViewById(R.id.timePicker);
        RadioGroup radioGroup = customView.findViewById(R.id.notificationRadioGroup);

        // TimePicker의 기본값을 현재 시간 + 10분으로 설정
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MINUTE, 10); // 현재 시간에 10분 더하기
        timePicker.setHour(calendar.get(Calendar.HOUR_OF_DAY));
        timePicker.setMinute(calendar.get(Calendar.MINUTE));

        // 2. AlertDialog를 생성합니다.
        new AlertDialog.Builder(this)
                .setTitle("메모 및 알림 설정")
                .setView(customView) // 팝업창의 내용으로 커스텀 레이아웃을 사용
                .setPositiveButton("추가", (dialog, which) -> {
                    // 3. '추가' 버튼 클릭 시
                    // 사용자가 선택한 시간과 알림 옵션을 가져
                    int hour = timePicker.getHour();
                    int minute = timePicker.getMinute();
                    final String selectedTime = String.format(Locale.KOREA, "%02d:%02d", hour, minute);
                    int checkedRadioButtonId = radioGroup.getCheckedRadioButtonId();
                   final int selectedNotificationTime;

                    if (checkedRadioButtonId == R.id.radio_10_min) {
                        selectedNotificationTime = 10;
                    } else if (checkedRadioButtonId == R.id.radio_30_min) {
                        selectedNotificationTime = 30;
                    } else if (checkedRadioButtonId == R.id.radio_1_hour) {
                        selectedNotificationTime = 60;
                    } else if (checkedRadioButtonId == R.id.radio_on_time) {
                        selectedNotificationTime = 0;
                    } else {
                        selectedNotificationTime = 10; // 기본값
                    }

                    // 4. 모든 정보를 담아 DB에 저장하고 알림을 설정
                    databaseExecutor.execute(() -> {
                        Schedule newSchedule = new Schedule(selectedDate, selectedTime, eventContent, "memo", selectedNotificationTime);
                        long id = scheduleDao.insert(newSchedule);
                        newSchedule.id = (int) id;

                        mainHandler.post(() -> {
                            eventInput.setText("");
                            updateUI();
                            scheduleNotification(newSchedule);
                        });
                    });
                })
                .setNegativeButton("취소", null)
                .show();
    }

    // 선택된 날짜의 일정 목록을 DB에서 불러와 화면에 표시하는 메소드
    private void updateScheduleList() {
        databaseExecutor.execute(() -> {
            routeList.clear(); // 기존 목록 초기화
            memoList.clear();
            List<Schedule> schedules = scheduleDao.getSchedulesByDate(selectedDate);
            for (Schedule schedule : schedules) {
                if ("route".equals(schedule.type)) {
                    routeList.add(schedule);
                } else {
                    memoList.add(schedule);
                }
            }
            // UI 작업은 메인 스레드에서 수행
            mainHandler.post(() -> {
                routeAdapter.notifyDataSetChanged(); // 어댑터에 데이터 변경 알림
                memoAdapter.notifyDataSetChanged();
                // 일정이 하나도 없으면 "일정이 없습니다" 텍스트를 보여줌
                emptyText.setVisibility(routeList.isEmpty() && memoList.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    // 달력에 일정이 있는 날짜에 빨간 점을 찍어주는 데코레이터를 새로고침하는 메소드
    private void refreshCalendarDecorators() {
        databaseExecutor.execute(() -> {
            List<Schedule> allSchedules = scheduleDao.getAll();
            List<CalendarDay> eventDates = new ArrayList<>();
            for (Schedule schedule : allSchedules) {
                try {
                    String[] parts = schedule.date.split("-");
                    eventDates.add(CalendarDay.from(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            mainHandler.post(() -> {
                calendarView.removeDecorators(); // 기존 점들 모두 제거
                calendarView.addDecorator(new EventDecorator(Color.RED, eventDates));
            });
        });
    }

    // 화면의 모든 UI(일정 목록, 달력 데코레이터)를 한번에 갱신하는 통합 메소드
    private void updateUI() {
        updateScheduleList();
        refreshCalendarDecorators();
    }

    // 일정을 길게 눌렀을 때 삭제 확인 팝업을 보여주는 메소드
    private void showDeleteDialog(Schedule schedule) {
        new AlertDialog.Builder(this)
                .setTitle("일정 삭제")
                .setMessage("이 일정을 삭제하시겠습니까?")
                .setPositiveButton("삭제", (dialog, which) -> {
                    databaseExecutor.execute(() -> {
                        cancelNotification(schedule); // 예약된 알림 취소
                        scheduleDao.delete(schedule); // DB에서 일정 삭제
                        mainHandler.post(this::updateUI); // UI 새로고침
                    });
                })
                .setNegativeButton("취소", null)
                .show();
    }

    // 특정 일정에 대한 알림을 시스템에 예약하는 메소드
    private void scheduleNotification(Schedule schedule) {
        if (schedule.time == null || schedule.time.isEmpty()) return;

        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, AlarmReceiver.class);
        intent.putExtra("SCHEDULE_CONTENT", schedule.content);
        intent.putExtra("NOTIFICATION_ID", schedule.id);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, schedule.id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // "yyyy-MM-dd"와 "HH:mm" 형식의 문자열로부터 Calendar 객체 생성
        String[] dateParts = schedule.date.split("-");
        String[] timeParts = schedule.time.split(":");

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.YEAR, Integer.parseInt(dateParts[0]));
        calendar.set(Calendar.MONTH, Integer.parseInt(dateParts[1]) - 1);
        calendar.set(Calendar.DAY_OF_MONTH, Integer.parseInt(dateParts[2]));
        calendar.set(Calendar.HOUR_OF_DAY, Integer.parseInt(timeParts[0]));
        calendar.set(Calendar.MINUTE, Integer.parseInt(timeParts[1]));
        calendar.set(Calendar.SECOND, 0);

        // 사용자가 선택한 '알림 시간(분)'만큼 실제 일정 시간에서 빼서 알람 시간 설정
        calendar.add(Calendar.MINUTE, -schedule.notificationTime);

        // 계산된 알람 시간이 현재 시간보다 과거이면 설정하지 않음
        if (calendar.getTimeInMillis() < System.currentTimeMillis()) {
            Log.d("AlarmTest", "알람 시간이 과거이므로 설정하지 않습니다.");
            return;
        }

        // 안드로이드 12(S) 이상에서는 정확한 알람 권한이 있는지 확인
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                // 권한이 있으면, 기기가 잠든 상태에서도 깨워서 정확한 시간에 알람을 울리도록 설정
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
                Toast.makeText(this, notificationOptions[getOptionIndex(schedule.notificationTime)] + "에 알림이 설정되었습니다.", Toast.LENGTH_SHORT).show();
            } else {
                // 권한이 없으면 설정 안내 팝업을 띄움
                showPermissionGuideDialog();
            }
        } else { // 안드로이드 12 미만 버전에서는 바로 설정
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
            Toast.makeText(this, notificationOptions[getOptionIndex(schedule.notificationTime)] + "에 알림이 설정되었습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    // 알림 시간(분)을 사람이 읽기 좋은 문자열로 바꿔주는 헬퍼 메소드
    private int getOptionIndex(int minutes) {
        if (minutes == 10) return 0;
        if (minutes == 30) return 1;
        if (minutes == 60) return 2;
        if (minutes == 0) return 3;
        return 0; // 예외 케이스
    }

    // '정확한 알람' 권한이 없을 때, 설정 화면으로 안내하는 팝업을 보여주는 메소드
    private void showPermissionGuideDialog() {
        new AlertDialog.Builder(this)
                .setTitle("알림 권한 필요")
                .setMessage("정확한 시간에 알림을 받으려면 '알람 및 리마인더' 권한이 필요합니다. 설정 화면으로 이동하여 권한을 허용해주세요.")
                .setPositiveButton("설정으로 이동", (dialog, which) -> {
                    Intent intent = new Intent();
                    // 안드로이드 12 (S) 버전 이상에서만 동작
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        intent.setAction(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                    }
                    startActivity(intent);
                })
                .setNegativeButton("취소", null)
                .show();
    }

    // 앱 실행 시 '알림 표시' 권한을 확인하고, 없으면 요청하는 메소드 (안드로이드 13 이상)
    private void checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST_CODE);
            }
        }
    }

    // 권한 요청 결과에 대한 콜백 메소드
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "알림 권한이 허용되었습니다.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "알림을 받으려면 권한을 허용해야 합니다.", Toast.LENGTH_LONG).show();
            }
        }
    }

    // 예약된 알림을 취소하는 메소드
    private void cancelNotification(Schedule schedule) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, AlarmReceiver.class);

        // 알림을 등록할 때와 '완벽하게 동일한' PendingIntent를 만들어야 취소할 수 있습니다.
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this,
                schedule.id, // 취소할 알림의 고유 ID
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        alarmManager.cancel(pendingIntent); // 알람 취소
    }
}