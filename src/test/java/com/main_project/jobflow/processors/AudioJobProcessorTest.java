package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.AudioJobInput;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AudioJobProcessorTest {

    private final AudioJobInput input = AudioJobInput.builder().url("https://youtu.be/dQw4w9WgXcQ").build();

    @Test
    void process_describesTheConversionFromTheInput() {
        AudioJobProcessor processor = new AudioJobProcessor(new WorkSimulator(Duration.ZERO, 0.0));

        assertThat(processor.process(input).getDescription())
                .isEqualTo("Audio di https://youtu.be/dQw4w9WgXcQ convertito in MP3");
    }

    @Test
    void process_failsWithOneOfTheKnownReasons() {
        AudioJobProcessor processor = new AudioJobProcessor(new WorkSimulator(Duration.ZERO, 1.0));

        assertThatThrownBy(() -> processor.process(input))
                .isInstanceOf(JobProcessingException.class)
                .extracting(Throwable::getMessage)
                .isIn(AudioJobProcessor.FAILURE_REASONS);
    }
}
