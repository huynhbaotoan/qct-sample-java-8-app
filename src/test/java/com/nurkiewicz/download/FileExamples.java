package com.nurkiewicz.download;

import java.io.File;
import java.net.URL;
import java.util.UUID;

public class FileExamples {

	// Fixed UUIDs prevent classloader-isolation issues when Spring Boot 3.x loads test
	// beans in a separate classloader (causing UUID.randomUUID() to produce different
	// values in the test class vs the Spring context).
	public static final UUID TXT_FILE_UUID = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
	public static final FilePointer TXT_FILE = txtFile();
	public static final UUID NOT_FOUND_UUID = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");

	private static FileSystemPointer txtFile() {
		final URL resource = FileStorageStub.class.getResource("/download.txt");
		final File file = new File(resource.getFile());
		return new FileSystemPointer(file);
	}


}
