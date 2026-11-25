package com.gremlinkitchen.backend.generation.spi;

import com.gremlinkitchen.backend.dto.PantryResponse;

/**
 * Read-only port onto the pantry (feature 003), decoupling recipe generation from that feature's
 * own service layer.
 */
public interface PantryReader {

    PantryResponse read();
}
