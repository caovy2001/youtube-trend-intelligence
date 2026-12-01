package com.example.youtubetrend.common.exception;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class ManualAiSupportTest {
    @AfterEach
    void clearRequestContext() { RequestContextHolder.resetRequestAttributes(); }

    @Test
    void textTaskCanBeCompletedAndConsumedByOriginalRequest() {
        ManualAiRequiredException required = assertThrows(ManualAiRequiredException.class,
            () -> ManualAiSupport.responseOrRequest("Summarize this topic"));
        assertEquals("TEXT", required.getKind());
        assertEquals("Summarize this topic", required.getPrompt());
        ManualAiSupport.complete(required.getTaskId(), "ChatGPT answer");
        setTaskHeader(required.getTaskId());
        assertEquals("ChatGPT answer", ManualAiSupport.responseOrRequest("ignored prompt"));
        ManualAiRequiredException next = assertThrows(ManualAiRequiredException.class,
            () -> ManualAiSupport.responseOrRequest("New operation"));
        assertNotEquals(required.getTaskId(), next.getTaskId());
    }

    @Test
    void textTaskRejectsBlankResponseAndImageCompletion() {
        ManualAiRequiredException required = assertThrows(ManualAiRequiredException.class,
            () -> ManualAiSupport.responseOrRequest("Prompt"));
        assertThrows(IllegalArgumentException.class, () -> ManualAiSupport.complete(required.getTaskId(), "  "));
        assertThrows(IllegalArgumentException.class, () -> ManualAiSupport.completeImage(required.getTaskId(), new byte[]{1,2,3}));
    }

    @Test
    void imageTaskAcceptsPngAndReturnsItToOriginalRequest() throws Exception {
        ManualAiRequiredException required = assertThrows(ManualAiRequiredException.class,
            () -> ManualAiSupport.imageOrRequest("Create a documentary image"));
        assertEquals("IMAGE", required.getKind());
        byte[] png = imageBytes("png");
        ManualAiSupport.completeImage(required.getTaskId(), png);
        setTaskHeader(required.getTaskId());
        assertArrayEquals(png, ManualAiSupport.imageOrRequest("ignored prompt"));
    }

    @Test
    void imageTaskRejectsNonPngImageEvenWhenItCanBeDecoded() throws Exception {
        ManualAiRequiredException required = assertThrows(ManualAiRequiredException.class,
            () -> ManualAiSupport.imageOrRequest("Create an image"));
        assertThrows(IllegalArgumentException.class,
            () -> ManualAiSupport.completeImage(required.getTaskId(), imageBytes("jpeg")));
    }

    @Test
    void imageTaskRejectsTextCompletion() {
        ManualAiRequiredException required = assertThrows(ManualAiRequiredException.class,
            () -> ManualAiSupport.imageOrRequest("Create an image"));
        assertThrows(IllegalArgumentException.class,
            () -> ManualAiSupport.complete(required.getTaskId(), "not an image"));
    }

    private void setTaskHeader(String taskId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Manual-AI-Task", taskId);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private byte[] imageBytes(String format) throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, output));
        return output.toByteArray();
    }
}
