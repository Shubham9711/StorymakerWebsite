package com.storymaker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * StoryMaker Platform — Spring Boot Entry Point
 *
 * @EnableAsync is required for non-blocking AI generation tasks.
 * When a user triggers story/video generation, the controller returns
 * immediately with a job ID and the actual work runs in a managed thread pool.
 */
@SpringBootApplication
@EnableAsync
public class StoryMakerApplication {

    public static void main(String[] args) {
        SpringApplication.run(StoryMakerApplication.class, args);
    }
}
