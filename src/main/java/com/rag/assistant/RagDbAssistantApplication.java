package com.rag.assistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class RagDbAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagDbAssistantApplication.class, args);
        System.out.println("""
                
                ╔═══════════════════════════════════════════════════╗
                ║       RAG Database Assistant is running!          ║
                ║                                                   ║
                ║  API:      http://localhost:8080/api/query        ║
                ║  Schema:   http://localhost:8080/api/schema       ║
                ║  Health:   http://localhost:8080/api/health       ║
                ║  H2 Console: http://localhost:8080/h2-console     ║
                ╚═══════════════════════════════════════════════════╝
                """);
    }
}
