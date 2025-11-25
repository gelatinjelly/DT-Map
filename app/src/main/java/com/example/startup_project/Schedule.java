package com.example.startup_project;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "schedule_table")
public class Schedule {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String date;
    public String time;
    public String content;
    public String type;
    public int notificationTime;

    public Schedule(int id, @NonNull String date, String time, String content, String type, int notificationTime) {
        this.id = id;
        this.date = date;
        this.content = content;
        this.type = type;
        this.time = time;
        this.notificationTime = notificationTime;
    }

    @Ignore
    public Schedule(@NonNull String date, String time, String content, String type, int notificationTime) {
        this.date = date;
        this.content = content;
        this.type = type;
        this.time = time;
        this.notificationTime = notificationTime;
    }
}
