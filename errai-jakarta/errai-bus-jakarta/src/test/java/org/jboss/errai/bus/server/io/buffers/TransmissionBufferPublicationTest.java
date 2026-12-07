package org.jboss.errai.bus.server.io.buffers;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.jboss.errai.bus.server.io.ByteWriteAdapter;
import org.junit.Test;
import static org.junit.Assert.*;

public class TransmissionBufferPublicationTest {
  private static byte[] read(TransmissionBuffer buffer, BufferColor color) throws IOException {
    final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    buffer.read(new ByteWriteAdapter() {
      public void write(int b) { bytes.write(b); }
      public void write(byte b) { bytes.write(b); }
      public void write(byte[] b) throws IOException { bytes.write(b); }
      public void flush() {}
    }, color);
    return bytes.toByteArray();
  }

  @Test(timeout = 5000) public void failedInputDoesNotBlockLaterWrites() throws Exception {
    TransmissionBuffer buffer = TransmissionBuffer.create(16, 8);
    BufferColor color = BufferColor.getNewColor();
    try {
      buffer.write(2, new InputStream() {
        int count;
        public int read() throws IOException {
          if (count++ == 0) return 1;
          throw new IOException("broken input");
        }
      }, color);
      fail("Expected failure");
    } catch (IOException expected) { assertEquals("broken input", expected.getMessage()); }
    assertEquals(0, buffer.getHeadSequence());
    buffer.write(new ByteArrayInputStream(new byte[]{7, 8}), color);
    assertArrayEquals(new byte[]{7, 8}, read(buffer, color));
  }

  @Test public void shortInputIsRejectedWithoutPublishing() throws Exception {
    TransmissionBuffer buffer = TransmissionBuffer.create(16, 8);
    try {
      buffer.write(2, new ByteArrayInputStream(new byte[]{1}), BufferColor.getNewColor());
      fail("Expected EOF");
    } catch (EOFException expected) { assertEquals(0, buffer.getHeadSequence()); }
  }

  @Test public void allocationIncludesHeaderAndDoesNotOverflowInteger() throws Exception {
    TransmissionBuffer buffer = TransmissionBuffer.create(16, 8);
    BufferColor color = BufferColor.getNewColor();
    for (int size : new int[]{-1, 124, 128, Integer.MAX_VALUE}) {
      try {
        buffer.write(size, new ByteArrayInputStream(new byte[0]), color);
        fail("Accepted " + size);
      } catch (IOException expected) { assertEquals(0, buffer.getHeadSequence()); }
    }
    byte[] largest = new byte[123];
    Arrays.fill(largest, (byte) 9);
    buffer.write(new ByteArrayInputStream(largest), color);
    assertArrayEquals(largest, read(buffer, color));
  }

  @Test public void payloadSurvivesRepeatedWraparound() throws Exception {
    for (TransmissionBuffer buffer : new TransmissionBuffer[]{TransmissionBuffer.create(16, 8),
            TransmissionBuffer.createDirect(16, 8)}) {
      BufferColor color = BufferColor.getNewColor();
      for (int round = 0; round < 100; round++) {
        byte[] payload = new byte[19 + round % 17];
        Arrays.fill(payload, (byte) round);
        buffer.write(new ByteArrayInputStream(payload), color);
        assertArrayEquals(payload, read(buffer, color));
      }
    }
  }

  @Test(timeout = 5000) public void slowInputCannotPublishIncompleteChunksOrBlockAnotherColor() throws Exception {
    TransmissionBuffer buffer = TransmissionBuffer.create(16, 8);
    BufferColor slow = BufferColor.getNewColor(), fast = BufferColor.getNewColor();
    CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      Future<?> first = executor.submit(() -> {
        buffer.write(1, new InputStream() {
          public int read() throws IOException {
            entered.countDown();
            try { if (!release.await(3, TimeUnit.SECONDS)) throw new IOException("timeout"); }
            catch (InterruptedException e) { throw new IOException(e); }
            return 42;
          }
        }, slow);
        return null;
      });
      assertTrue(entered.await(2, TimeUnit.SECONDS));
      assertEquals(0, buffer.getHeadSequence());
      buffer.write(new ByteArrayInputStream(new byte[]{7}), fast);
      assertArrayEquals(new byte[]{7}, read(buffer, fast));
      assertArrayEquals(new byte[0], read(buffer, slow));
      release.countDown();
      first.get(2, TimeUnit.SECONDS);
      assertArrayEquals(new byte[]{42}, read(buffer, slow));
    } finally { release.countDown(); executor.shutdownNow(); }
  }

  @Test public void interruptedWriterDoesNotReserveSpace() throws Exception {
    TransmissionBuffer buffer = TransmissionBuffer.create(16, 8);
    Thread.currentThread().interrupt();
    try {
      buffer.write(new ByteArrayInputStream(new byte[]{1}), BufferColor.getNewColor());
      fail("Expected interruption");
    } catch (InterruptedIOException expected) {
      assertTrue(Thread.currentThread().isInterrupted());
      assertEquals(0, buffer.getHeadSequence());
    } finally { Thread.interrupted(); }
  }

  @Test(timeout = 5000) public void concurrentColorsRemainIsolated() throws Exception {
    TransmissionBuffer buffer = TransmissionBuffer.create(16, 1024);
    ExecutorService executor = Executors.newFixedThreadPool(8);
    List<BufferColor> colors = new ArrayList<>();
    List<Future<?>> writes = new ArrayList<>();
    try {
      for (int worker = 0; worker < 8; worker++) {
        BufferColor color = BufferColor.getNewColor();
        colors.add(color);
        final byte value = (byte) worker;
        writes.add(executor.submit(() -> {
          for (int i = 0; i < 50; i++) buffer.write(new ByteArrayInputStream(new byte[]{value}), color);
          return null;
        }));
      }
      for (Future<?> write : writes) write.get(3, TimeUnit.SECONDS);
      assertEquals(400, buffer.getHeadSequence());
      for (int worker = 0; worker < 8; worker++) {
        byte[] expected = new byte[50];
        Arrays.fill(expected, (byte) worker);
        assertArrayEquals(expected, read(buffer, colors.get(worker)));
      }
    } finally { executor.shutdownNow(); }
  }
}
