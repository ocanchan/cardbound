package com.cardbound.compat.buddycards;

import com.cardbound.card.CardProviders;

/** Call only after checking {@code ModList.get().isLoaded("buddycards")}: this class (and the provider) import Buddycards classes. */
public final class BuddycardsCompat {
    private BuddycardsCompat() {}

    public static void init() { CardProviders.register(new BuddycardsProvider()); }
}
