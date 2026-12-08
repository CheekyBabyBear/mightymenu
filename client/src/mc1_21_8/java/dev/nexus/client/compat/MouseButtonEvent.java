package dev.nexus.client.compat;

/** 1.21.8 and older pass mouse clicks as (x, y, button); the common screens use this record. */
public record MouseButtonEvent(double x, double y, int button) {}
