package com.example.bugloc.util;

import java.io.*;
import java.nio.file.*;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;

public class UnzipUtil {
    public static void unzipToDir(InputStream zipInputStream, Path destDir) throws IOException {
        try (ZipArchiveInputStream zis = new ZipArchiveInputStream(zipInputStream)) {
            ZipArchiveEntry entry;
            while ((entry = zis.getNextZipEntry()) != null) {
                if (entry.isDirectory()) continue;
                Path outPath = destDir.resolve(entry.getName()).normalize();
                if (!outPath.startsWith(destDir)) continue;
                Files.createDirectories(outPath.getParent());
                try (OutputStream out = Files.newOutputStream(outPath)) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = zis.read(buffer)) > 0) out.write(buffer, 0, len);
                }
            }
        }
    }
}
