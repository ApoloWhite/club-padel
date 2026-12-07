package com.clubpadel.padel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto de entrada del sistema. Cada paquete que está al lado de esta clase
 * (usuarios, socios, planes, ...) es un módulo del monolito modular.
 */
@SpringBootApplication
@EnableScheduling
public class PadelApplication {

    public static void main(String[] args) {
        SpringApplication.run(PadelApplication.class, args);
    }
}
