// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Last modified on Mon 30 Apr 2007 at  9:25:48 PST by lamport  
//      modified on Thu Feb  8 23:32:12 PST 2001 by yuanyu   

package tlc2.tool.queue;

import static tlc2.tool.queue.DiskStateQueue2TLA.trace;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import tlc2.output.EC;
import tlc2.output.MP;
import tlc2.tool.TLCState;
import tlc2.tool.queue.DiskStateQueue2TLA.Action;
import tlc2.util.StatePoolReader;
import tlc2.util.StatePoolWriter;
import tlc2.value.ValueInputStream;
import tlc2.value.ValueOutputStream;
import util.Assert;
import util.FileUtil;

/**
 * A {@link DiskStateQueue} uses the local hard disc as a backing store for
 * states. An in-memory buffer of size {@link DiskStateQueue}{@link #BufSize}
 */
public class DiskStateQueue extends StateQueue {
	// TODO dynamic bufsize based on current VM parameters?
	private final static int BufSize = Integer.getInteger(DiskStateQueue.class.getName() + ".BufSize", 8192);

	/*
	 * Invariants: I1. Entries in deqBuf are in the indices: [deqIndex,
	 * deqBuffer.length ) I2. Entries in enqBuf are in the indices: [ 0,
	 * enqIndex ) I3. 0 <= deqIndex <= deqBuf.length, where deqIndex == 0 =>
	 * buffer full deqIndex == deqBuf.length => buffer empty I4. 0 <= enqIndex
	 * <= enqBuf.length, where enqIndex == 0 => buffer empty enqIndex ==
	 * enqBuf.length => buffer full
	 */

	/* Fields */
	private final String filePrefix;
	protected TLCState[] deqBuf, enqBuf;
	protected int deqIndex, enqIndex;
	protected StatePoolReader reader;
	protected StatePoolWriter writer;
	/**
	 * The SPC takes care of deleting swap files on the lower end of the range
	 * (loPool, hiPool). It terminates, when the first checkpoint is written at
	 * which point checkpointing itself takes care of removing obsolete swap
	 * files.
	 */
	protected final StatePoolCleaner cleaner;
	private int loPool, hiPool, lastLoPool, newLastLoPool;
	private File loFile;

	// TESTING ONLY!
	DiskStateQueue() throws IOException {
		this(Files.createTempDirectory("DiskStateQueue").toFile().toString());
	}

	/* Constructors */
	public DiskStateQueue(String diskdir) {
		this(diskdir, false); // sTLA+
	}

	// sTLA+: `later` says that the three threads start when there is something for them to do, see `start`.
	DiskStateQueue(String diskdir, boolean later) {
		this.deqBuf = new TLCState[BufSize];
		this.enqBuf = new TLCState[BufSize];
		this.deqIndex = BufSize;
		this.enqIndex = 0;
		this.loPool = 1;
		this.hiPool = 0;
		this.lastLoPool = 0;
		this.filePrefix = diskdir + FileUtil.separator;
		File rFile = new File(this.filePrefix + Integer.toString(0));
		this.reader = new StatePoolReader(BufSize, rFile);
		this.reader.setDaemon(true);
		this.loFile = new File(this.filePrefix + Integer.toString(this.loPool));
		this.writer = new StatePoolWriter(BufSize, this.reader);
		this.writer.setDaemon(true);
		this.cleaner = new StatePoolCleaner();
		this.cleaner.setDaemon(true);
		if (!later) {
			this.start(); // sTLA+
		}
	}

	// sTLA+: the three threads wait until a page goes to the disk. In most runs that never happens. So those of a model
	// checker start with the first page, or when a checkpoint is read.
	private boolean started;

	private void start() {
		if (!this.started) {
			this.started = true;
			this.reader.start();
			this.writer.start();
			this.cleaner.start();
		}
	}

	final void enqueueInner(TLCState state) {
		if (this.enqIndex == this.enqBuf.length) {
			// enqBuf is full; flush it to disk
			try {
				String pstr = Integer.toString(this.hiPool);
				File file = new File(this.filePrefix + pstr);
				// trace(Action.SpillBegin);
				this.start(); // sTLA+
				this.written.put(this.enqBuf[0].uid, this.enqBuf[this.enqBuf.length - 1].uid); // sTLA+
				this.enqBuf = this.writer.doWork(this.enqBuf, file);
				this.hiPool++;
				this.enqIndex = 0;
				// trace(Action.SpillEnd);
			} catch (Exception e) {
				Assert.fail(EC.SYSTEM_ERROR_WRITING_STATES,
						new String[] { "queue", (e.getMessage() == null) ? e.toString() : e.getMessage() });
			}
		}
		this.enqBuf[this.enqIndex++] = state;
		// trace(Action.Enq);
	}

	final TLCState dequeueInner() {
		if (this.deqIndex == this.deqBuf.length) {
			this.fillDeqBuffer();
		}
		final TLCState state = this.deqBuf[this.deqIndex++];
		// trace(Action.Deq);
		return state;
	}
	
	/* (non-Javadoc)
	 * @see tlc2.tool.queue.StateQueue#peekInner()
	 */
	TLCState peekInner() {
		if (this.deqIndex == this.deqBuf.length) {
			this.fillDeqBuffer();
		}
		// trace(Action.Peek);
		return this.deqBuf[this.deqIndex];
	}

	// sTLA+: what `stla.spec.Store` needs. A state that goes through the disk comes back with a list of all sets that
	// TLC had kept as they were written, and that can be noticed. So the store must not move a state from one page
	// into another one, and when it gives states back, the pages have to be those that TLC would have now.

	/** With one worker: the first and the last state of each page that was written to the disk, by their places in the trace file. */
	public final java.util.TreeMap<Long, Long> written = new java.util.TreeMap<>();

	/** Hands on all states in their order, without taking them. Those on the disk are read once more. */
	public final synchronized void each(final java.util.function.Consumer<TLCState> to) throws IOException {
		for (int i = this.deqIndex; i < this.deqBuf.length; i++) {
			to.accept(this.deqBuf[i]);
		}
		if (this.loPool <= this.hiPool) {
			try {
				this.writer.ensureWritten();
			} catch (final InterruptedException e) {
				throw new IOException(e);
			}
		}
		for (int p = this.loPool - 1; p < this.hiPool; p++) {
			final ValueInputStream vis = new ValueInputStream(new File(this.filePrefix + Integer.toString(p)));
			try {
				for (int i = 0; i < this.deqBuf.length; i++) {
					final TLCState state = TLCState.Empty.createEmpty();
					state.read(vis);
					to.accept(state);
				}
			} finally {
				vis.close();
			}
		}
		for (int i = 0; i < this.enqIndex; i++) {
			to.accept(this.enqBuf[i]);
		}
	}
	/** How many states are in the page that is read, how many full pages follow, how many states are in the page that is written, and how many a page has. */
	public final synchronized int[] pages() {
		return new int[] { this.deqBuf.length - this.deqIndex, this.hiPool - this.loPool + 1, this.enqIndex, this.enqBuf.length };
	}
	/** The states in the page that is written become the page that is read, as when the first one of them is taken. There must be no others. */
	public final synchronized void turn() {
		this.fillDeqBuffer();
	}

	private final void fillDeqBuffer() {
		try {
			if (this.loPool + 1 <= this.hiPool) {
				// We are sure there are disk files.
				if (this.loPool + 1 >= this.hiPool) {
					// potential read-write conflict on a file
					// trace(Action.AwaitWriteBegin);
					this.writer.ensureWritten();
					// trace(Action.AwaitWriteEnd);
				}
				// trace(Action.LoadPoolBegin);
				this.deqBuf = this.reader.doWork(this.deqBuf, this.loFile);
				this.deqIndex = 0;
				this.loPool++;
				String pstr = Integer.toString(this.loPool);
				this.loFile = new File(this.filePrefix + pstr);
				// trace(Action.LoadPoolEnd);
			} else {
				// We still need to check if a file is buffered.
				// trace(Action.AwaitWriteBegin);
				this.writer.ensureWritten();
				// trace(Action.AwaitWriteEnd);
				// trace(Action.TakeCacheBegin);
				TLCState[] buf = this.reader.getCache(this.deqBuf, this.loFile);
				if (buf != null) {
					this.deqBuf = buf;
					this.deqIndex = 0;
					this.loPool++;
					String pstr = Integer.toString(this.loPool);
					this.loFile = new File(this.filePrefix + pstr);
					// trace(Action.TakeCacheHit);
				} else {
					// copy entries from enqBuf to deqBuf.
					this.deqIndex = this.deqBuf.length - this.enqIndex;
					System.arraycopy(this.enqBuf, 0, this.deqBuf, this.deqIndex, this.enqIndex);
					this.enqIndex = 0;
					// trace(Action.TakeCacheMiss);
				}
			}
			// Notify the cleaner to do its job unless its waits for more work
			// to pile up.
			if ((loPool - lastLoPool) > 100) { //TODO Take BufSize into account. It defines the disc file size.
				synchronized (this.cleaner) {
					this.cleaner.deleteUpTo = loPool - 1;
					this.cleaner.notifyAll();
					// trace(Action.NotifyCleaner);
				}
			}
		} catch (Exception e) {
			Assert.fail(EC.SYSTEM_ERROR_READING_STATES, new String[] { "queue",
					(e.getMessage() == null) ? e.toString() : e.getMessage() });
		}
	}

	/* Checkpoint. */
	public final void beginChkpt() throws IOException {
		synchronized (this.cleaner) {
			// Checkpointing takes precedence over periodic cleaning
			// (cleaner would otherwise delete checkpoint files as it know
			// nothing of checkpoints).
			this.cleaner.finished = true;
			this.cleaner.notifyAll();
			// trace(Action.StartChkpt);
		}
		
		String filename = this.filePrefix + "queue.tmp";
		ValueOutputStream vos = new ValueOutputStream(filename);
		vos.writeLongNat(this.len);
		vos.writeInt(this.loPool);
		vos.writeInt(this.hiPool);
		vos.writeInt(this.enqIndex);
		vos.writeInt(this.deqIndex);
		for (int i = 0; i < this.enqIndex; i++) {
			this.enqBuf[i].write(vos);
		}
		for (int i = this.deqIndex; i < this.deqBuf.length; i++) {
			this.deqBuf[i].write(vos);
		}
		vos.close();
		this.newLastLoPool = this.loPool - 1;
		// trace(Action.BeginChkpt);
	}

	public final void commitChkpt() throws IOException {
		for (int i = this.lastLoPool; i < this.newLastLoPool; i++) {
			String pstr = Integer.toString(i);
			File oldPool = new File(this.filePrefix + pstr);
			if (!oldPool.delete()) {
				String msg = "DiskStateQueue.commitChkpt: cannot delete " + oldPool;
				throw new IOException(msg);
			}
		}
		this.lastLoPool = this.newLastLoPool;
		File oldChkpt = new File(this.filePrefix + "queue.chkpt");
		File newChkpt = new File(this.filePrefix + "queue.tmp");
		if ((oldChkpt.exists() && !oldChkpt.delete()) || !newChkpt.renameTo(oldChkpt)) {
			String msg = "DiskStateQueue.commitChkpt: cannot delete " + oldChkpt;
			throw new IOException(msg);
		}
		// trace(Action.CommitChkpt);
	}

	public final void recover() throws IOException {
		String filename = this.filePrefix + "queue.chkpt";
		ValueInputStream vis = new ValueInputStream(filename);
		this.len = vis.readLongNat();
		this.loPool = vis.readInt();
		this.hiPool = vis.readInt();
		this.enqIndex = vis.readInt();
		this.deqIndex = vis.readInt();
		this.lastLoPool = this.loPool - 1;

		for (int i = 0; i < this.enqIndex; i++) {
			this.enqBuf[i] = TLCState.Empty.createEmpty();
			this.enqBuf[i].read(vis);
		}
		for (int i = this.deqIndex; i < this.deqBuf.length; i++) {
			this.deqBuf[i] = TLCState.Empty.createEmpty();
			this.deqBuf[i].read(vis);
		}
		vis.close();
		// sTLA+: all states that wait come from the disk, but none that is found from now on. If the page that is written is empty, the last one that waits is in the page that is read.
		this.written.put(0L, this.enqIndex > 0 ? this.enqBuf[this.enqIndex - 1].uid : this.deqIndex < this.deqBuf.length ? this.deqBuf[this.deqBuf.length - 1].uid : -1L);
		File file = new File(this.filePrefix + Integer.toString(this.lastLoPool));
		boolean canRead = (this.lastLoPool < this.hiPool);
		this.start(); // sTLA+
		this.reader.restart(file, canRead);
		String pstr = Integer.toString(this.loPool);
		this.loFile = new File(this.filePrefix + pstr);
		// trace(Action.Recover);
	}

	public void finishAll() {
		super.finishAll();
		this.writer.setFinished();
		synchronized (this.reader) {
			this.reader.setFinished();
			this.reader.notifyAll();
			// trace(Action.FinishReader);
		}
		synchronized (this.cleaner) {
			this.cleaner.finished = true;
			this.cleaner.notifyAll();
			// trace(Action.FinishCleaner);
		}
	}

	private class StatePoolCleaner extends Thread {

		private volatile boolean finished = false;
		public int deleteUpTo;
		
		private StatePoolCleaner() {
			super("TLCStatePoolCleaner");
		}

		/* (non-Javadoc)
		 * @see java.lang.Thread#run()
		 */
		public void run() {
			try {
				synchronized (this) {
					while (!this.finished) {
						this.wait();
						if (this.finished) {
							// trace(Action.CleanerExit);
							return;
						}
						
						for (int i = lastLoPool; i < deleteUpTo; i++) {
							final File oldPoolFile = new File(filePrefix + Integer.toString(i));
							if (!oldPoolFile.delete()) {
								// No reason to terminate/kill TLC when the cleanup fails.
								// Contrary to StatePoolReader/Write, cleanup is optional
								// functionality whose purpose is to prevent the disc from
								// filling up. If the cleaner fails, the user can still
								// manually delete the files.
								MP.printWarning(EC.SYSTEM_ERROR_CLEANING_POOL, oldPoolFile.getCanonicalPath());
							}
						}
						lastLoPool = deleteUpTo;
						// trace(Action.Clean);
					}
				}
			} catch (Exception e) {
				// Assert.printStack(e);
				MP.printError(EC.SYSTEM_ERROR_CLEANING_POOL, e.getMessage(), e);
				System.exit(1);
			}
		}
	}

	/* (non-Javadoc)
	 * @see tlc2.tool.queue.IStateQueue#delete()
	 */
	@Override
	public void delete() {
		finishAll();
		new File(this.filePrefix).delete();
		// trace(Action.Delete);
	}
}
