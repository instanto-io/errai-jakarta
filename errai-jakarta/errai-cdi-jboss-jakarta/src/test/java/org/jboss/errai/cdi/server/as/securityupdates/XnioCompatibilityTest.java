/*
 * Copyright (C) 2026 Errai Jakarta contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jboss.errai.cdi.server.as.securityupdates;

import static org.junit.Assert.*;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.xnio.ChannelPipe;
import org.xnio.OptionMap;
import org.xnio.Options;
import org.xnio.Xnio;
import org.xnio.XnioWorker;
import org.xnio.channels.Channels;
import org.xnio.channels.StreamChannel;

/** Runtime coverage for the XNIO dependencies used by the embedded server tools. */
public class XnioCompatibilityTest {
    @Test(timeout = 15000)
    public void nioProviderCanStartAndStopAWorker() throws Exception {
        Xnio xnio = Xnio.getInstance("nio", getClass().getClassLoader());
        assertEquals("nio", xnio.getName());
        XnioWorker worker = xnio.createWorker(OptionMap.create(Options.WORKER_IO_THREADS, 1));
        try {
            CountDownLatch executed = new CountDownLatch(1);
            worker.execute(executed::countDown);
            assertTrue("Worker did not execute its task", executed.await(5, TimeUnit.SECONDS));
        } finally {
            worker.shutdownNow();
            assertTrue("Worker did not stop", worker.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test(timeout = 15000)
    public void apiAndNioProviderCanTransferData() throws Exception {
        XnioWorker worker = Xnio.getInstance("nio", getClass().getClassLoader())
                .createWorker(OptionMap.create(Options.WORKER_IO_THREADS, 1));
        try {
            ChannelPipe<StreamChannel, StreamChannel> pipe = worker.createFullDuplexPipe();
            try (StreamChannel left = pipe.getLeftSide(); StreamChannel right = pipe.getRightSide()) {
                byte[] message = "Errai transport".getBytes(StandardCharsets.UTF_8);
                ByteBuffer outgoing = ByteBuffer.wrap(message);
                while (outgoing.hasRemaining()) {
                    assertTrue("Write timed out", Channels.writeBlocking(left, outgoing, 2, TimeUnit.SECONDS) > 0);
                }
                ByteBuffer incoming = ByteBuffer.allocate(message.length);
                while (incoming.hasRemaining()) {
                    assertTrue("Read timed out", Channels.readBlocking(right, incoming, 2, TimeUnit.SECONDS) > 0);
                }
                assertArrayEquals(message, incoming.array());
            }
        } finally {
            worker.shutdownNow();
            assertTrue("Worker did not stop", worker.awaitTermination(5, TimeUnit.SECONDS));
        }
    }
}
