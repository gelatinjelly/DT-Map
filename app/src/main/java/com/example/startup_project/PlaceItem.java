package com.example.startup_project;

public class PlaceItem {
    String name;
    double x;
    double y;
    double distance;
    
    public PlaceItem(String name, double x, double y, double distance) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.distance = distance;
    }
    
    public String getName() {
        return name;
    }
    
    public double getx() {
        return  x;
    }
    
    public double gety() {
        return y;
    }
    
    @Override
    public String toString() {
        return name; // 리스트에서 이름만 보이게
    }

    public double getDistance() {
        return distance;
    }
}
