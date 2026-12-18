package br.reinos.dados;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
/** A migração aditiva só prossegue depois de guardar os YAML existentes. */
public final class Migracao {
    private Migracao(){}
    public static void preparar(File pasta) throws IOException {
        Path raiz=pasta.toPath();Files.createDirectories(raiz);Path selo=raiz.resolve("migracao-0.5.0.ok");if(Files.exists(selo))return;
        Path backup=raiz.resolve("backups").resolve("antes-0.5.0-"+System.currentTimeMillis());Files.createDirectories(backup);
        for(String nome:new String[]{"dados.yml","obras.yml","eventos.yml","config.yml"}){Path origem=raiz.resolve(nome);if(Files.exists(origem))Files.copy(origem,backup.resolve(nome));}
        Files.writeString(selo,"Backup inicial da migração: "+backup.getFileName()+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }
    public static void prepararCultivosCidadaos(File pasta) throws IOException {
        Path raiz=pasta.toPath();Files.createDirectories(raiz);
        Path selo=raiz.resolve("migracao-cultivos-cidadaos.ok");if(Files.exists(selo))return;
        Path backup=raiz.resolve("backups").resolve("antes-cultivos-cidadaos-"+System.currentTimeMillis());
        Files.createDirectories(backup);
        for(String nome:new String[]{"dados.yml","obras.yml","evolucao.yml","eventos.yml","config.yml"}) {
            Path origem=raiz.resolve(nome);if(Files.exists(origem))Files.copy(origem,backup.resolve(nome));
        }
        Files.writeString(selo,"Backup antes da progressão por obras: "+backup.getFileName()+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }

    public static void prepararSangueDefesas(File pasta) throws IOException {
        Path raiz=pasta.toPath();Files.createDirectories(raiz);Path selo=raiz.resolve("migracao-sangue-defesas.ok");if(Files.exists(selo))return;
        Path backup=raiz.resolve("backups").resolve("antes-sangue-defesas-"+System.currentTimeMillis());Files.createDirectories(backup);
        for(String nome:new String[]{"dados.yml","eventos.yml","evolucao.yml","obras.yml","config.yml","defesas.yml","sangue-rios.yml"}){
            Path origem=raiz.resolve(nome);if(Files.exists(origem))Files.copy(origem,backup.resolve(nome));
        }
        Files.writeString(selo,"Backup antes de sangue e defesas: "+backup.getFileName()+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }

}
