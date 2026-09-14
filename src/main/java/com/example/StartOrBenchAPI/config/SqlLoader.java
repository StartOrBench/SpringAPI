package com.example.StartOrBenchAPI.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class SqlLoader {

    public String load(String path){
     try {
        String normalizedPath = path.startsWith("/") ? path.substring(1) : path;

        Resource resource = new ClassPathResource("sql/" + normalizedPath);
        return new String(resource.getInputStream().readAllBytes());

     } catch (IOException ex) {
         throw new RuntimeException("Unable to load SQL file: " + path, ex);
     }
    }
}
