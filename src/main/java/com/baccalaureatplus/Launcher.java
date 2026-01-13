package com.baccalaureatplus;

/**
 * Classe Launcher pour démarrer l'application JavaFX
 * 
 * Cette classe est nécessaire pour créer un JAR exécutable avec Maven
 * car JavaFX requiert que la classe principale n'étende pas Application
 * lorsqu'on utilise le plugin maven-shade-plugin.
 */
public class Launcher {
    
    /**
     * Point d'entrée principal de l'application
     * Délègue le démarrage à MainApp
     */
    public static void main(String[] args) {
        MainApp.main(args);
    }
}
