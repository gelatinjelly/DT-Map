package com.example.startup_project;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ScheduleDao {
    @Query("SELECT * FROM schedule_table WHERE date = :date")
    List<Schedule> getSchedulesByDate(String date);
    @Query("SELECT * FROM schedule_table")
    List<Schedule> getAll();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(Schedule schedule);


    @Delete
    void delete(Schedule schedule);
}
