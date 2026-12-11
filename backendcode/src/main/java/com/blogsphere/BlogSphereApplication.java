package com.blogsphere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BlogSphereApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlogSphereApplication.class, args);
    }
}
