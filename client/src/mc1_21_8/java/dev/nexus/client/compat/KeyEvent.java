package dev.nexus.client.compat;

/** 1.21.8 and older pass key presses as (key, scancode, modifiers); the common screens use this record. */
public record KeyEvent(int key, int scancode, int modifiers) {}
