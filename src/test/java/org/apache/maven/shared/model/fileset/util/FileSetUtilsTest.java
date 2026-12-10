/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.shared.model.fileset.util;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.util.Arrays;

import org.apache.commons.io.FileUtils;
import org.apache.maven.shared.model.fileset.FileSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Test the FileSet
 */
class FileSetUtilsTest {
    @TempDir
    File testDirectory;

    /**
     * @throws IOException if any
     */
    @Test
    void getIncludedFiles() throws Exception {
        File directory = setupTestDirectory("testGetIncludedFiles");

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addInclude("**/included.txt");

        FileSetManager fileSetManager = new FileSetManager();

        String[] included = fileSetManager.getIncludedFiles(set);

        assertEquals(1, included.length);
    }

    @Test
    void defaultExcludesSkipVcsIgnoreFiles() throws Exception {
        File directory = new File(testDirectory, "testDefaultExcludesSkipVcsIgnoreFiles");
        Files.createDirectories(directory.toPath());
        Files.write(new File(directory, "included.txt").toPath(), new byte[] {1});
        File sub = new File(directory, "sub");
        Files.createDirectories(sub.toPath());
        Files.write(new File(sub, ".gitignore").toPath(), new byte[] {1});
        Files.write(new File(sub, ".cvsignore").toPath(), new byte[] {1});

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());

        FileSetManager fileSetManager = new FileSetManager();

        assertEquals(Arrays.asList("included.txt"), Arrays.asList(fileSetManager.getIncludedFiles(set)));
        assertTrue(Arrays.asList(fileSetManager.getExcludedFiles(set)).contains("sub" + File.separator + ".gitignore"));

        set.setUseDefaultExcludes(false);
        assertEquals(3, fileSetManager.getIncludedFiles(set).length);
    }

    @Test
    void deleteKeepsVcsIgnoreFilesWithDefaultExcludes() throws Exception {
        File directory = new File(testDirectory, "testDeleteKeepsVcsIgnoreFiles");
        Files.createDirectories(directory.toPath());
        Files.write(new File(directory, "included.txt").toPath(), new byte[] {1});
        File sub = new File(directory, "sub");
        Files.createDirectories(sub.toPath());
        File gitignore = new File(sub, ".gitignore");
        File cvsignore = new File(sub, ".cvsignore");
        Files.write(gitignore.toPath(), new byte[] {1});
        Files.write(cvsignore.toPath(), new byte[] {1});

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());

        new FileSetManager().delete(set);

        assertTrue(gitignore.exists(), ".gitignore must survive delete with default excludes");
        assertTrue(cvsignore.exists(), ".cvsignore must survive delete with default excludes");
        assertFalse(new File(directory, "included.txt").exists());
    }

    @Test
    void includesDontFollowSymlinks() throws Exception {
        File directory = setupTestDirectory("testIncludesDontFollowSymlinks");
        File subdir = new File(directory, directory.getName());

        createSymlink(directory, subdir);

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addInclude("**/included.txt");
        set.setFollowSymlinks(false);

        FileSetManager fileSetManager = new FileSetManager();

        String[] included = fileSetManager.getIncludedFiles(set);

        assertEquals(1, included.length);
    }

    @Test
    void deleteDontFollowSymlinks() throws Exception {
        File directory = setupTestDirectory("testDeleteDontFollowSymlinks");
        File subdir = new File(directory, directory.getName());

        createSymlink(directory, subdir);

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addInclude("**/included.txt");
        set.addInclude("**/" + subdir.getName());
        set.setFollowSymlinks(false);

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertFalse(subdir.exists());
    }

    /**
     * @throws IOException if any
     */
    @Test
    void delete() throws Exception {
        File directory = setupTestDirectory("testDelete");
        File subdirFile = new File(directory, "subdir/excluded.txt");

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addInclude("**/included.txt");
        set.addInclude("**/subdir");

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertFalse(subdirFile.exists(), "file in marked subdirectory still exists.");
    }

    /**
     * @throws Exception if any
     */
    @Test
    void deleteDanglingSymlink() throws Exception {
        File directory = setupTestDirectory("testDeleteDanglingSymlink");
        File targetFile = new File(directory, "test.txt");
        File linkFile = new File(directory, "symlink");

        createSymlink(targetFile, linkFile);

        targetFile.delete();

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addInclude("**");

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertFalse(directory.exists(), "directory still exists");
    }

    /**
     * @throws Exception if any
     */
    @Test
    void deleteExcludeParentOfExcludedFile() throws Exception {
        File directory = setupTestDirectory("testDeleteExcludeParentOfExcludedFile");

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addExclude("*excluded*");
        set.setFollowSymlinks(true);

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertTrue(new File(directory, "excluded.txt").exists(), "excluded file has been deleted");
    }

    /**
     * @throws Exception if any
     */
    @Test
    void deleteExcludeParentOfExcludedDir() throws Exception {
        File directory = setupTestDirectory("testDeleteExcludeParentOfExcludedDir");

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addExclude("*excluded*");
        set.setFollowSymlinks(true);

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertTrue(new File(directory, "excluded").exists(), "excluded directory has been deleted");
    }

    /**
     * @throws Exception if any
     */
    @Test
    void deleteExcludeFollowSymlinks() throws Exception {
        File directory = setupTestDirectory("testDeleteExcludeFollowSymlinks");

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addExclude("*excluded*");
        set.setFollowSymlinks(true);

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertTrue(new File(directory, "excluded.txt").exists(), "excluded file has been deleted");
        assertTrue(new File(directory, "excluded").exists(), "excluded directory has been deleted");
        assertFalse(new File(directory, "included.txt").exists(), "included file has not been deleted");
    }

    /**
     * @throws Exception if any
     */
    @Test
    void deleteExcludeDontFollowSymlinks() throws Exception {
        File directory = setupTestDirectory("testDeleteExcludeDontFollowSymlinks");

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addExclude("*excluded*");
        set.setFollowSymlinks(false);

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertTrue(new File(directory, "excluded.txt").exists(), "excluded file has been deleted");
        assertTrue(new File(directory, "excluded").exists(), "excluded directory has been deleted");
        assertFalse(new File(directory, "included.txt").exists(), "included file has not been deleted");
    }

    @Test
    void deleteDontFollowSymlinksButDeleteThem() throws Exception {
        File directory = setupTestDirectory("testDeleteDontFollowSymlinksButDeleteThem");

        createSymlink(new File(directory, "excluded"), new File(directory, "dirlink"));
        createSymlink(new File(directory, "excluded.txt"), new File(directory, "filelink"));
        createSymlink(new File(directory, "excluded"), new File(directory, "dir0/dirlink"));
        createSymlink(new File(directory, "excluded.txt"), new File(directory, "dir1/filelink"));

        FileSet set = new FileSet();
        set.setDirectory(directory.getPath());
        set.addExclude("*excluded*");
        set.setFollowSymlinks(false);

        FileSetManager fileSetManager = new FileSetManager();

        fileSetManager.delete(set);

        assertTrue(new File(directory, "excluded.txt").exists(), "excluded file has been deleted");
        assertTrue(new File(directory, "excluded").exists(), "excluded directory has been deleted");
        assertFalse(new File(directory, "dirlink").exists(), "included dirlink has not been deleted");
        assertFalse(new File(directory, "filelink").exists(), "included filelink has not been deleted");
        assertFalse(new File(directory, "dir0").exists(), "included directory has not been deleted");
        assertFalse(new File(directory, "dir1").exists(), "included directory has not been deleted");
    }

    private void createSymlink(File target, File link) {
        if (link.exists()) {
            link.delete();
        }

        try {
            Files.createSymbolicLink(link.toPath(), target.toPath());
        } catch (IOException | SecurityException | UnsupportedOperationException ex) {
            // assume failure to create a symlink is because the system does not support
            // them and not because the symlink creation failed.
            assumeTrue(false);
        }
    }

    private File setupTestDirectory(String directoryName) throws IOException {
        URL sourceResource = getClass().getClassLoader().getResource(directoryName);

        if (sourceResource == null) {
            fail("Source directory for test: " + directoryName + " cannot be found.");
        }

        File sourceDir = new File(URLDecoder.decode(sourceResource.getPath(), "UTF-8"));

        String testBase = System.getProperty("testBase", "target/test-directories");

        File testDir = new File(testDirectory, testBase + "/" + directoryName);
        if (testDir.mkdirs()) {
            FileUtils.copyDirectory(sourceDir, testDir);
            return testDir;
        } else {
            throw new IOException("Could not create test directory " + testDir);
        }
    }
}
