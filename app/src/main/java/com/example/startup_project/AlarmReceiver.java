package com.example.startup_project;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class AlarmReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "schedule_notification_channel";

    @Override
    public void onReceive(Context context, Intent intent) {
        // 알림 채널 생성 (Oreo 이상)
        Log.d("AlarmTest", "========================================");
        Log.d("AlarmTest", "AlarmReceiver가 실행되었습니다!");
        Log.d("AlarmTest", "========================================");

        createNotificationChannel(context);

        // 알림 클릭 시 CalendarActivity를 열기 위한 Intent
        Intent mainIntent = new Intent(context, CalendarActivity.class);
        mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, mainIntent, PendingIntent.FLAG_IMMUTABLE);

        // intent로부터 데이터 가져오기
        String scheduleContent = intent.getStringExtra("SCHEDULE_CONTENT");
        int notificationId = intent.getIntExtra("NOTIFICATION_ID", 0);

        // 알림 빌더
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground) // TODO: 적절한 아이콘으로 변경하세요
                .setContentTitle("일정 알림")
                .setContentText(scheduleContent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true); // 클릭하면 알림 사라짐

        // 알림 표시
        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        Log.d("AlarmTest", "알림을 생성합니다. 내용: " + scheduleContent);
        notificationManager.notify(notificationId, builder.build());
    }

    private void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "일정 알림 채널";
            String description = "설정한 일정에 대한 알림을 받습니다.";
            int importance = NotificationManager.IMPORTANCE_HIGH;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);

            NotificationManager notificationManager = context.getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(channel);
        }
    }
}