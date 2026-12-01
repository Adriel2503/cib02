package com.soundboxd.tools;

import com.soundboxd.security.PasswordHasher;

/**
 * Herramienta para generar los hashes BCrypt de los usuarios de ejemplo.
 * Las claves NO se escriben en el código ni se suben al repositorio: se pasan como argumentos
 * en IntelliJ (Run > Edit Configurations > Program arguments), con el formato:
 *     usuario1=ClaveDeEjemplo1 usuario2=ClaveDeEjemplo2
 * Imprime "usuario  hash". No va en src/main: es un apoyo, no parte del sistema.
 */
public class GeneradorHashes {
    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Uso: GeneradorHashes usuario1=Clave1 usuario2=Clave2 ...");
            return;
        }
        for (String par : args) {
            int i = par.indexOf('=');
            if (i <= 0 || i == par.length() - 1) {
                System.out.println("Argumento no válido (se espera usuario=clave): " + par.split("=")[0]);
                continue;
            }
            System.out.println(par.substring(0, i) + "\t" + PasswordHasher.hash(par.substring(i + 1)));
        }
    }
}
