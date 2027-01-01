package pl.edu.pw.ddm.platform.core.data.dto;

import java.io.File;

import lombok.Value;

@Value
public class StoredJarDto {

    private String id;
    private String originalName;
    private File file;

}
