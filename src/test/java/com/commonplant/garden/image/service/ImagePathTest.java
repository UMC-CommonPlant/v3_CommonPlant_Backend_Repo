package com.commonplant.garden.image.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImagePathTest {

    @Test
    void createsDomainImageDirectories() {
        assertThat(ImagePath.place("PLACE01").directory())
                .isEqualTo("images/places/PLACE01");
        assertThat(ImagePath.plant("PLACE01", 42L).directory())
                .isEqualTo("images/places/PLACE01/plants/42");
        assertThat(ImagePath.memo("PLACE01", 42L, 7L).directory())
                .isEqualTo("images/places/PLACE01/plants/42/memos/7");
        assertThat(ImagePath.user("user_nano-id").directory())
                .isEqualTo("images/users/user_nano-id");
    }

    @Test
    void rejectsUnsafePathSegments() {
        assertThatThrownBy(() -> ImagePath.place("../other-place"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImagePath.plant("PLACE01", 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
