package com.example.pdf.flyingsaucer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Variants;

class FlyingSaucerVariantsTest {

    @Test
    void fastCompressionKeepsTheDesignWithABiggerFile() throws Exception {
        byte[] standard = Variants.generateAndVerify(new FlyingSaucerGenerator(FlyingSaucerGenerator.Variant.DEFAULT));
        byte[] fast = Variants.generateAndVerify(new FlyingSaucerGenerator(FlyingSaucerGenerator.Variant.FAST_COMPRESSION));

        System.out.printf(Locale.ROOT, "Flying Saucer file size: %d KB at level 9, %d KB at level 1%n",
                standard.length / 1024, fast.length / 1024);
        assertThat(fast.length).isGreaterThanOrEqualTo(standard.length);
    }
}
