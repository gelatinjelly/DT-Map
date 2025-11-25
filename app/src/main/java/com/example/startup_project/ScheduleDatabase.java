package com.example.startup_project;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {Schedule.class}, version = 1)
public abstract class ScheduleDatabase extends RoomDatabase {
    private static ScheduleDatabase instance;

    public abstract  ScheduleDao scheduleDao();

    public static synchronized ScheduleDatabase getInstance(Context context) {
        if(instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(),
                    ScheduleDatabase.class, "schedule_database")
                    .fallbackToDestructiveMigration() // ← 버전 바뀌면 DB 초기화
                    .build();
        }
        return instance;
    }
}
