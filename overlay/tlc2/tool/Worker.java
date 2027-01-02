// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Copyright (c) 2024, Oracle and/or its affiliates.
// Last modified on Mon 30 Apr 2007 at 14:01:40 PST by lamport  
//      modified on Wed Dec  5 15:35:42 PST 2001 by yuanyu   

package tlc2.tool;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedList;

import tla2sany.semantic.ExprNode;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.SemanticNode;
import tlc2.TLCGlobals;
import tlc2.output.EC;
import tlc2.output.MP;
import tlc2.tool.fp.FPSet;
import tlc2.tool.impl.CallStackTool;
import tlc2.tool.impl.Tool;
import tlc2.tool.impl.Tool.Mode;
import tlc2.tool.queue.IStateQueue;
import tlc2.util.BufferedRandomAccessFile;
import tlc2.util.Context;
import tlc2.util.IStateWriter;
import tlc2.util.IdThread;
import tlc2.util.SetOfStates;
import tlc2.util.statistics.FixedSizedBucketStatistics;
import tlc2.util.statistics.IBucketStatistics;
import tlc2.value.impl.CounterExample;
import util.Assert;
import util.Assert.TLCRuntimeException;
import util.FileUtil;
import util.WrongInvocationException;

public final class Worker extends IdThread implements IWorker, INextStateFunctor {

	protected static final boolean coverage = TLCGlobals.Coverage.isActionEnabled();
	protected static final boolean variableCoverage = TLCGlobals.Coverage.isVariableEnabled();
	private static final int INITIAL_CAPACITY = 16;
	
	/**
	 * Multi-threading helps only when running on multiprocessors. TLC can
	 * pretty much eat up all the cycles of a processor running single threaded.
	 * We expect to get linear speedup with respect to the number of processors.
	 */
	private final ModelChecker tlc;
	private final Tool tool;
	private final Mode mode;
	private final IStateQueue squeue;
	private final FPSet theFPSet;
	private final IStateWriter allStateWriter;
	private IBucketStatistics outDegree; // sTLA+: not final, see `back`
	private final String filename;
	private final BufferedRandomAccessFile raf;
	private final boolean checkDeadlock;
	private final stla.spec.Run compiled;
	/** sTLA+: the number of the worker that goes over an error once more, to find the places of the call. */ static final int AGAIN = 4223;
	/** sTLA+: with several workers, whoever fails waits for the others; and when this one has begun with its state. */
	private final stla.spec.Turns turns;
	private long onset, generated;
	/** sTLA+: the behavior graph, if it is not TLC's own. */
	private final stla.spec.Live live;

	private long lastPtr;
	private long statesGenerated;
	private int unseenSuccessorStates = 0;
	private volatile int maxLevel = 0;

	// SZ Feb 20, 2009: changed due to super type introduction
	public Worker(int id, AbstractChecker tlc, ITool tool, String metadir, String specFile) throws IOException {
		super(id);
		// SZ 12.04.2009: added thread name
		this.setName("TLC Worker " + id);
		this.tlc = (ModelChecker) tlc;
		this.checkLiveness = this.tlc.checkLiveness;
		this.checkDeadlock = this.tlc.checkDeadlock;
		this.tool = (Tool) tool;
		this.mode = this.tool.getMode();
		this.squeue = this.tlc.theStateQueue;
		this.theFPSet = this.tlc.theFPSet;
		this.allStateWriter = this.tlc.allStateWriter;
		this.live = this.tlc.liveCheck instanceof stla.spec.Live ? (stla.spec.Live) this.tlc.liveCheck : null;
		// Without temporal properties and a dump of the states, only tests that can be compiled look at a next state.
		// The one that `ModelChecker` makes to go over an error once more never searches, so it gets no code. Making some could fail: `TLCModelValue` may have made a model value meanwhile that no permutation knows.
		this.compiled = id == AGAIN ? null : stla.spec.Run.of(this.tool, this.allStateWriter, this, !this.checkLiveness && stla.spec.Run.silent(this.allStateWriter), this.tlc.liveCheck, this.squeue);
		this.turns = id == AGAIN ? null : stla.spec.Turns.of(this.squeue, this.tool);
		if (this.turns != null && this.checkLiveness) { this.turns.of(this.tlc.liveCheck); }
		this.outDegree = new FixedSizedBucketStatistics(this.getName(), 32); // maximum outdegree of 32 appears sufficient for now.
		this.setName("TLCWorkerThread-" + String.format("%03d", id));

		this.filename = metadir + FileUtil.separator + specFile + "-" + myGetId();
		this.raf = new BufferedRandomAccessFile(filename + TLCTrace.EXT, "rw");
	}

	/**
   * This method gets a state from the queue, generates all the
   * possible next states of the state, checks the invariants, and
   * updates the state set and state queue.
	 */
	public void run() {
		TLCState curState = null;
		try {
			while (true) {
				if (this.compiled != null) this.compiled.store(this, this.theFPSet, this.squeue, this.tlc.trace); // sTLA+: goes on with plain numbers until TLC has to do a state
				if (this.turns != null) { this.turns.begin(this.myGetId()); } // sTLA+
				curState = this.squeue.sDequeue();
				if (curState == null) {
					synchronized (this.tlc) {
						this.tlc.setDone();
						this.tlc.notify();
					}
					//TODO: finishAll not inside the synchronized block above, while
					//inside in a similar construct below (Throwable catch)?!
					this.squeue.finishAll();
					return;
				}
				if (this.turns != null) { this.turns.took(this.myGetId()); } // sTLA+
				setCurrentState(curState);
				
				if (this.checkLiveness || mode == Mode.MC_DEBUG) {
					// Allocate iff liveness is checked.
					setOfStates = createSetOfStates();
					if (this.live != null) this.live.next(); // sTLA+
				}
				
				final long preNext = this.statesGenerated;
				if (this.turns != null) { this.onset = System.nanoTime(); this.generated = preNext; } // sTLA+
				try {
					if (this.compiled != null) this.compiled.next(this.tool, this, curState); else // sTLA+: the next states come from compiled code, unless `-Dstla.compile=false`
					this.tool.getNextStates(this, curState);
				} catch (final WrappingRuntimeException e) {
					if (this.live != null) { this.live.failed(); } // sTLA+
					// The next-state relation couldn't be evaluated. If doNextFailed itself throws
					// a Throwable, the catch block below will handle it.
					if (!this.exact(curState, e.unwrapState(), e.unwrapExp())) // sTLA+
					this.tlc.doNextFailed(curState, e.unwrapState(), e.unwrapExp());
				} catch (final Throwable notExpectedToHappen) {
					if (this.live != null) { this.live.failed(); } // sTLA+
					if (!this.exact(curState, null, notExpectedToHappen)) // sTLA+
					this.tlc.doNextFailed(curState, null, notExpectedToHappen);
				}
				
				if (this.checkDeadlock && preNext == this.statesGenerated) {
					// A deadlock is defined as a state without (seen or unseen) successor
					// states. In other words, evaluating the next-state relation for a state
					// yields no states.
	                this.doNextSetErr(curState, null, false, EC.TLC_DEADLOCK_REACHED, null);
				}
				
	            // Finally, add curState into the behavior graph for liveness checking:
	            if (this.checkLiveness)
	            {
	            	try {
	            		if (this.compiled == null || !this.compiled.lived()) // sTLA+: the store may have done this already
	            		doNextCheckLiveness(curState, setOfStates);
					} catch (final Throwable e) {
						this.tlc.doNextFailed(this.exactly != null ? this.exactly : curState, null, e); // sTLA+
	            	}
	            }
				
				this.outDegree.addSample(unseenSuccessorStates);
				unseenSuccessorStates = 0;
				if (this.turns != null) { this.turns.end(this.myGetId(), this.statesGenerated - this.generated); } // sTLA+
				if (this.compiled != null) { this.compiled.finish(); } // sTLA+: code is made when TLC is through with a state
				if (stla.spec.Run.PEEK != 0) { this.peek(); } // sTLA+: for tests
			}
		} catch (Throwable e) {
			// Something bad happened. Quit ...
			// Assert.printStack(e);
			resetCurrentState();
			if (this.turns != null) { this.turns.last(this.myGetId()); } // sTLA+
			synchronized (this.tlc) {
				if (this.tlc.setErrState(curState, null, true, EC.GENERAL)) {
					MP.printError(EC.GENERAL, e); // LL changed call 7 April 2012
				}
				this.squeue.finishAll();
				this.tlc.notify();
			}
			return;
		}
	}
	
	/* Liveness */
	
	private int multiplier = 1;

	private SetOfStates setOfStates;

	private final boolean checkLiveness;

	// sTLA+: the state that TLC would have after an error in a temporal property.
	private TLCState exactly;
	private final void doNextCheckLiveness(TLCState curState, SetOfStates liveNextStates) throws IOException {
		final long curStateFP = curState.fingerPrint();

		// Add the stuttering step:
		liveNextStates.put(curStateFP, curState, tool);
		this.tlc.allStateWriter.writeState(curState, curState, IStateWriter.IsUnseen, IStateWriter.Visualization.STUTTERING);

		// Contrary to exceptions that are thrown during the evaluation of the init
		// predicate and the next-state relation, the code below causes the call stack
		// to be printed first and only then the trace.  Ordinary safety checking first
		// prints the trace followed by the call stack.  The Toolbox is oblivious because
		// it parses the output.  Command-line users, however, might miss the call stack.
		// Perhaps, it would be best to attach CallStack to the exception and let the
		// global exception handling take care of it. Unfortunately, TLC's exception
		// handling is a mess: a) TLCRuntimException and EvalException overlap b)
		// CallStackTool cannot always be enabled at the site where exceptions
		// originate, and c) there is no global exception handling.
		// sTLA+: after an error the graph is only needed for a checkpoint, or if the search goes on.
		if (this.live != null && this.tlc.errState != null && !TLCGlobals.continuation && !TLCGlobals.chkptExplicitlyEnabled() && !AbstractChecker.LIVENESS_STATS && TLCGlobals.getNumWorkers() == 1) { this.live.over(); }
		try {
			this.tlc.liveCheck.addNextState(tlc.tool.noDebug(), curState, curStateFP, liveNextStates);
		} catch (EvalException | TLCRuntimeException e) {
			RuntimeException origExp = e;
			this.others(e, curState); // sTLA+
			synchronized (this.tlc) {
				this.goes(); // sTLA+
				if (this.tlc.printedLivenessErrorStack) {
					// Another worker beat us to printing an error trace.
					return; 
				}
				this.tlc.printedLivenessErrorStack= true;
				// sTLA+: once more on both, the state from here and TLC's own one, see `stla.spec.Exact`. TLC evaluates again below, too.
				final stla.spec.Exact x = this.again(curState, null, e, stla.spec.Exact.TEMPORAL);
				if (x != null) {
					x.all.put(curStateFP, x.state, tool);
					RuntimeException here = null;
					liveNextStates.resetNext();
					try {
						this.tlc.liveCheck.addNextState(tlc.tool.noDebug(), curState, curStateFP, liveNextStates);
					} catch (RuntimeException y) {
						here = y;
					}
					try {
						this.tlc.liveCheck.addNextState(tlc.tool.noDebug(), x.state, curStateFP, x.all);
					} catch (EvalException | TLCRuntimeException y) {
						if (stla.spec.Exact.differs(here, y)) { origExp = y; }
						this.exactly = curState = x.state;
						liveNextStates = x.all;
					} catch (RuntimeException y) {
						// TLC says below that such an error comes from evaluating twice.
					}
				}
				
				// liveCheck#addNextState throws an EvalException if, e.g., a Java module overrides throw one:
				// For example: `Cardinality(S) ~> ...` with `S` a naturals, ...

				// Reset the iterator before using it again after the call to addNextState above.
				liveNextStates.resetNext();

				// TODO: Try to pass DebugTool instead of tool.getLiveness to enable the TLC
				// debugger for liveness checking.
				final CallStackTool cTool = new CallStackTool(tlc.tool.noDebug());
				try {
					this.tlc.liveCheck.addNextState(cTool, curState, curStateFP, liveNextStates);
					// Regular evaluation with tlc.tool.getLiveness failed but CallStackTool
					// succeeded. This should never happen!
					Assert.fail(EC.GENERAL, origExp);
				} catch (EvalException | TLCRuntimeException rerunExp) {
					// liveCheck#addNextState is not side-effect free. For example, the behavior
					// (liveness) graph might have been changed and new GraphNodes been added. If
					// that's the case, calling addNextStates with the same parameters again causes
					// different exceptions. Those exception are bogus and should not be shown to the
					// user.
					// I don't expect equals to do the right thing(tm) for EvalException and/or
					// TLCRuntimeException. We effectively expect the same exception gets
					// throw by calling addNextState again.
					//assert origExp.getClass().isAssignableFrom(rerunExp.getClass());
					//assert origException.equals(rerunException);
					
					if (cTool.hasCallStack()) {
						// Tell ModelChecker.java not to re-run model-checking to re-create the error
						// stack because it was already re-created here.
						this.tlc.keepCallStack = false;
						// Do not handle the exception here but send it up the stack.
						// ModelChecker#doNextFailed puts this exception into context and prints the
						// current (prefix of) the behavior.
						MP.printError(EC.TLC_NESTED_EXPRESSION, cTool.toString());
					}
				}
				throw origExp;
			}
		}

		if (liveNextStates.capacity() > (multiplier * INITIAL_CAPACITY)) {
			// Increase initial size for as long as the set has to grow
			multiplier++;
		}
	}
	
	private final SetOfStates createSetOfStates() {
		return new SetOfStates(multiplier * INITIAL_CAPACITY);
	}
	
	@Override
	public SetOfStates getStates() {
		return setOfStates;
	}
	
	/* Statistics */

	@Override
	public final void incrementStatesGenerated(long l) {
		this.statesGenerated += l;		
	}
	
	final long getStatesGenerated() {
		return this.statesGenerated;
	}

	public final IBucketStatistics getOutDegree() {
		return this.outDegree;
	}
	
	public final int getMaxLevel() {
		return maxLevel;
	}

	final void setLevel(int level) {
		maxLevel = level;
	}

	/* Maintain trace file (to reconstruct error-trace) */
	
	/*
	 * Synchronize reads and writes to read a consistent union of all trace file
	 * fragments when one worker W wants to create the counter-example. Otherwise, we
	 * might not be able to correctly trace the path from state to an initial state.
	 * The W thread holds ModelChecker.this. The other workers might either: a) Wait
	 * on IStateQueue#sDequeue (waiting for a new state to be read from disk or
	 * added to the queue) b) Wait on ModelChecker.this (because they also found
	 * another counter-example but are blocked until we are done printing it) c)
	 * Wait on ModelChecker.this in Worker#run because the state queue is empty and
	 * they which to terminate. d) Run state space exploration The on-disk file of
	 * each worker's trace fragment is potentially inconsistent because the worker's
	 * cache in BufferedRandomAccessFile hasn't been flushed out.
	 */
	
	public final synchronized void writeState(final TLCState initialState, final long fp) throws IOException {
		// Write initial state to trace file.
		this.lastPtr = this.raf.getFilePointer();
		this.raf.writeLongNat(1L);
		this.raf.writeShortNat(myGetId());
		this.raf.writeLong(fp);
		
		// Add predecessor pointer to success state.
		initialState.workerId = (short) myGetId();
		initialState.uid = this.lastPtr;
	}

	public final synchronized void writeState(final TLCState curState, final long sucStateFp, final TLCState sucState) throws IOException {
		// Keep track of maximum diameter.
		maxLevel = Math.max(curState.getLevel() + 1, maxLevel);
		if (this.compiled != null && this.compiled.wrote(sucState)) { // sTLA+: the record is written when somebody needs it
			sucState.setPredecessor(curState);
			unseenSuccessorStates++;
			return;
		}
		
		// Write to trace file.
		this.lastPtr = this.raf.getFilePointer();
		this.raf.writeLongNat(curState.uid);
		this.raf.writeShortNat(curState.workerId);
		this.raf.writeLong(sucStateFp);
		
		// Add predecessor pointer to success state.
		sucState.workerId = (short) myGetId();
		sucState.uid = this.lastPtr;
		
		sucState.setPredecessor(curState);
		
    	unseenSuccessorStates++;
		
//		System.err.println(String.format("<<%s, %s>>: pred=<<%s, %s>>, %s -> %s", myGetId(), this.lastPtr, 
//				curState.uid, curState.workerId,
//				curState.fingerPrint(), sucStateFp));
	}

	// Read from previously written (see writeState) trace file.
	public final synchronized ConcurrentTLCTrace.Record readStateRecord(final long ptr) throws IOException {
		// Remember current tip of the file before we rewind.
		this.raf.mark();
		
		// rewind to position we want to read from.
		this.raf.seek(ptr);
		
		final long prev = this.raf.readLongNat();
		assert 0 <= ptr;
		
		final int worker = this.raf.readShortNat();
		assert 0 <= worker && worker < tlc.workers.length;
			
		final long fp = this.raf.readLong();
		assert tlc.theFPSet.contains(fp);
		
		// forward/go back back to tip of file.
		// This is only necessary iff TLC runs with '-continue'. In other words, state
		// space exploration continues after an error trace has been written.
		this.raf.seek(this.raf.getMark());
		
		return new ConcurrentTLCTrace.Record(prev, worker, fp);
	}
	
	/* Checkpointing */

	public final synchronized void beginChkpt() throws IOException {
		this.raf.flush();
		final DataOutputStream dos = FileUtil.newDFOS(filename + ".tmp");
		dos.writeLong(this.raf.getFilePointer());
		dos.writeLong(this.lastPtr);
		dos.close();
	}

	public final synchronized void commitChkpt() throws IOException {
		final File oldChkpt = new File(filename + ".chkpt");
		final File newChkpt = new File(filename + ".tmp");
		if ((oldChkpt.exists() && !oldChkpt.delete()) || !newChkpt.renameTo(oldChkpt)) {
			throw new IOException("Trace.commitChkpt: cannot delete " + oldChkpt);
		}
	}

	public final void recover() throws IOException {
		final DataInputStream dis = FileUtil.newDFIS(filename + ".chkpt");
		final long filePos = dis.readLong();
		this.lastPtr = dis.readLong();
		dis.close();
		this.raf.seek(filePos);
	}
	
	/* Enumerator */
	
	public final Enumerator elements() throws IOException {
		return new Enumerator();
	}

	public class Enumerator {

		private final long len;
		private final BufferedRandomAccessFile enumRaf;

		Enumerator() throws IOException {
			this.len = raf.getFilePointer();
			this.enumRaf = new BufferedRandomAccessFile(filename + TLCTrace.EXT, "r");
		}

		public boolean hasMoreFP() throws IOException {
			final long fpos = this.enumRaf.getFilePointer();
			if (fpos < this.len) {
				return true;
			}
			return false;
		}

		public long nextFP() throws IOException {
			this.enumRaf.readLongNat(); /* drop */
			this.enumRaf.readShortNat(); /* drop */
			return this.enumRaf.readLong();
		}

		public void close() throws IOException {
			this.enumRaf.close();
		}
	}
	
	//**************************************************************//

	@Override
	public final Object addElement(final TLCState state) {
		throw new WrongInvocationException("tlc2.tool.Worker.addElement(TLCState) should not be called");
	}

	@Override
	public final Object addElement(final TLCState curState, final Action action, final TLCState succState) {
	    if (coverage) { action.cm.incInvocations(); }
		this.statesGenerated++;
		
		try {
			if (!this.tool.isGoodState(succState)) {
				this.doNextSetErr(curState, succState, action);
				// It seems odd to subsume this under IVE, but we consider
				// it an invariant that the values of all variables have to
				// be defined.
				throw new InvariantViolatedException();
			}
			
			// Check if state is excluded by a state or action constraint.
			// Set the predecessor to make TLC!TLCGet("level") work in
			// state constraints, i.e. isInModel.
			final boolean inModel = (this.tool.isInModel(succState.setPredecessor(curState).setAction(action))
					&& this.tool.isInActions(curState, succState));
			
			// Check if state is new or has been seen earlier.
			boolean unseen = true;
			if (inModel) {
				unseen = !isSeenState(curState, succState, action);
			} else {
			if (this.compiled != null) { this.compiled.outside(succState); } // sTLA+
			if (allStateWriter.isConstrained()) {
				final ExprNode[] sConstraints = this.tool.getModelConstraints();
				for (int i = 0; i < sConstraints.length; i++) {
					if (!this.tool.isInModel(sConstraints[i], succState)) {
						this.allStateWriter.writeState(curState, succState, IStateWriter.IsNotInModel, action,
								sConstraints[i]);
					}
				}
				final ExprNode[] aConstraints = this.tool.getActionConstraints();
				for (int i = 0; i < aConstraints.length; i++) {
					if (!this.tool.isInActions(aConstraints[i], curState, succState)) {
						this.allStateWriter.writeState(curState, succState, IStateWriter.IsNotInModel, action,
								aConstraints[i]);
					}
				}
			}
			}
			
			// Check if succState violates any invariant:
			if (unseen) {
				if (this.doNextCheckInvariants(curState, succState)) {
					throw new InvariantViolatedException();
				}
			}
			
			// Check if the state violates any implied action. We need to do it
			// even if succState is not new.
			if (this.doNextCheckImplied(curState, succState)) {
				throw new InvariantViolatedException();
			}
			
			if (inModel && unseen) {
				// The state is inModel, unseen and neither invariants
				// nor implied actions are violated. It is thus eligible
				// for further processing by other workers.
				this.squeue.sEnqueue(succState);
				if (variableCoverage) { 
					for (final OpDeclNode odn : TLCState.vars) {
						odn.count(succState.lookup(odn.getName()));
					}
				}
			}
			return this;
		} catch (Exception e) {
			// We can't throw Exception here because it would violate the contract of
			// tlc2.tool.INextStateFunctor.addElement(TLCState, Action, TLCState). Thus,
			// wrap the exception regardless of whether it is a (unchecked) runtime
			// exception or not. We expect the outer code in run(..) above to unwrap this
			// exception.  As a bonus, we can attach succState and send it up the stack.
			throw new WrappingRuntimeException(e, succState);
		}
	}
	
	@Override
	public TLCState addUnsatisfiedState(final TLCState curState, final Action action, final TLCState succState,
			final SemanticNode pred, final Context c) {
		if (this.allStateWriter.isConstrained()) {
			this.allStateWriter.writeState(curState, succState, IStateWriter.IsNotInModel, action, pred);
		}
		return succState;
	}	
	
	@SuppressWarnings("serial")
	/**
	 * sTLA+: what {@link #addElement(TLCState, Action, TLCState)} does with a next state of which only the fingerprint is known. The state
	 * is made if it is new, or if something goes wrong. The constraints and the implied actions hold.
	 */
	public final void addFingerprint(final TLCState curState, final long fp) {
		this.statesGenerated++;
		TLCState succState = null;
		try {
			if (this.theFPSet.put(fp)) { return; }
			succState = this.compiled.state();
			this.writeState(curState, fp, succState);
			if (!this.compiled.valid() && this.doNextCheckInvariants(curState, succState)) {
				throw new InvariantViolatedException();
			}
			this.squeue.sEnqueue(succState);
		} catch (Exception e) {
			throw new WrappingRuntimeException(e, succState == null ? this.compiled.state() : succState);
		}
	}

	/** sTLA+: the same for a temporal property that this worker has found violated itself. */
	public final void violated() throws IOException { this.graph = true; try { this.others(null, null); } finally { this.graph = false; } }
	private boolean graph;
	/** sTLA+: this worker has the right to print. */
	public final void goes() { if (this.turns != null) { this.turns.goes(this.myGetId()); } }
	/** sTLA+: before an error is reported, or something that is violated (null): if the others have stood still so far, they do some states now, as they would have in TLC meanwhile. */
	private void others(final Throwable e, final TLCState s) throws IOException {
		if (this.turns != null) { this.turns.comes(this.myGetId()); }
		if (this.turns != null && this.tlc.errState != null) { this.turns.late(this.myGetId(), this.statesGenerated - this.generated); } else if (this.turns != null) { final long d = this.theFPSet.size() - this.squeue.size(), n = this.statesGenerated - this.generated; this.turns.others(this.myGetId(), e, this.graph, n, Math.max(1L, n) / Math.max(1., (this.tlc.getStatesGenerated() - this.tlc.getInitialStatesGenerated() - n) / (double) Math.max(1L, d - 1)), d, this.tlc.getInitialStatesGenerated(), System.nanoTime() - this.onset, this.compiled, () -> s == null || e != null && n == 0 ? -1 : stla.spec.Turns.cost(this.tool, s, n, this.unseenSuccessorStates), () -> this.tlc.errState != null || this.tlc.done); this.turns.waits(this.myGetId()); }
	}
	// sTLA+: an error on the states that TLC would have, see `stla.spec.Exact`. As in TLC, whoever fails first reports it, and the others go on until then. With `-continue`, something that is violated has often been reported before, and the error that ends the run comes after it.
	private stla.spec.Exact again(final TLCState curState, final TLCState succState, final Throwable e, final int what) throws IOException {
		if (this.tlc.errState != null && !TLCGlobals.continuation) { return null; }
		return stla.spec.Run.exact(this.compiled, this.tool, this.tlc.liveCheck, !stla.spec.Run.silent(this.allStateWriter), this.tlc.trace, this.squeue, (w, place) -> ((Worker) this.tlc.workers[w]).step(place), curState, succState, e, what, this.multiplier);
	}
	/** Reports an error of the next states or of a constraint. False if it has to stay as it is. */
	private boolean exact(final TLCState curState, final TLCState succState, final Throwable e) throws Throwable {
		this.others(e, curState);
		synchronized (this.tlc) {
			this.goes();
			final stla.spec.Exact x = this.again(curState, succState, e, stla.spec.Exact.STEP);
			if (x != null) { this.tlc.doNextFailed(x.state, x.next, x.error); }
			return x != null;
		}
	}
	/** The same for an invariant or an implied action. Comes back if the error has to stay as it is. */
	private void exact(final TLCState curState, final TLCState succState, final Exception e, final int ec, final String name) throws IOException, WorkerException, Exception {
		final int what = ec == EC.TLC_INVARIANT_EVALUATION_FAILED ? stla.spec.Exact.INVARIANT : stla.spec.Exact.STEP;
		this.others(e, curState);
		synchronized (this.tlc) {
			this.goes();
			final stla.spec.Exact x = this.again(curState, succState, e, what);
			if (x != null) { this.tlc.doNextEvalFailed(x.state, x.next, ec, name, (Exception) x.error); }
		}
	}
	/** One record of the trace file: the place of the state before, its worker, and the fingerprint. For a negative place, that of the last record, or -1 if there is none. */
	private synchronized long[] step(final long place) throws IOException {
		if (place < 0) { return new long[] { this.raf.getFilePointer() == 0L ? -1L : this.lastPtr }; }
		this.raf.mark();
		this.raf.seek(place);
		final long[] r = { this.raf.readLongNat(), this.raf.readShortNat(), this.raf.readLong() };
		this.raf.seek(this.raf.getMark());
		return r;
	}

	// sTLA+: what `stla.spec.Store` tells a worker about the states that it has done itself.

	/** Writes down the way to a new state, as {@link #writeState(TLCState, long, TLCState)} does. */
	public final synchronized long record(final long uid, final int worker, final long fp) throws IOException {
		this.lastPtr = this.raf.getFilePointer();
		this.raf.writeLongNat(uid);
		this.raf.writeShortNat(worker);
		this.raf.writeLong(fp);
		return this.lastPtr;
	}
	/**
	 * Whether the search has ended with an error, and nobody needs all states any more: TLC only prints the trace and the numbers of states. It needs them to go on with `-continue`, for a checkpoint at the end, to evaluate the last state
	 * once more with the call stack, and if somebody wants to keep the files.
	 */
	public final boolean ends() {
		return this.tlc.errState != null && !this.tlc.keepCallStack && !TLCGlobals.continuation && !TLCGlobals.chkptExplicitlyEnabled() && !AbstractChecker.LIVENESS_STATS && !ModelChecker.VETO_CLEANUP;
	}
	/** Whether this worker has written down no state yet. */
	public final synchronized boolean blank() throws IOException { return this.raf.getFilePointer() == 0L; }
	/** The same for an initial state, as {@link #writeState(TLCState, long)} does. */
	public final synchronized long initial(final long fp) throws IOException {
		return this.record(1L, myGetId(), fp);
	}
	/** For the initial states that code has made. */
	final stla.spec.Run compiled() { return this.compiled; }
	/** Some next states of the present one are done: how many there were, how many of them were new, and their level. */
	public final void some(final long generated, final int unseen, final int level) {
		this.statesGenerated += generated;
		this.unseenSuccessorStates += unseen;
		if (unseen > 0 && level > maxLevel) { maxLevel = level; }
	}
	/** What {@link #addElement(TLCState, Action, TLCState)} does with a next state that is new and inside of the constraints. */
	public final void finish(final TLCState curState, final Action action, final TLCState succState) {
		this.statesGenerated++;
		try {
			this.writeState(curState, 0L, succState);
			if (this.checkLiveness && !this.compiled.counts()) { this.live.saw(succState.fingerPrint()); this.setOfStates.put(succState.fingerPrint(), succState, tool); }
			if (this.doNextCheckInvariants(curState, succState)) {
				throw new InvariantViolatedException();
			}
			if (this.doNextCheckImplied(curState, succState)) {
				throw new InvariantViolatedException();
			}
			this.squeue.sEnqueue(succState);
		} catch (Exception e) {
			throw new WrappingRuntimeException(e, succState);
		}
	}
	/** One state is done: how many next states there were, how many of them were new, and their level. */
	public final void done(final long generated, final int unseen, final int level) {
		this.statesGenerated += generated;
		if (level > maxLevel) { maxLevel = level; }
		this.outDegree.addSample(unseen);
	}
	/** Many states are done: how many next states they had, and from `from` on how many of them had 0, 1, ... new ones; the last of these 32 numbers is for all others. */
	public final void done(final long generated, final long[] degrees, final int from, final int level) {
		this.statesGenerated += generated;
		if (level > maxLevel) { maxLevel = level; }
		for (int i = 0; i < 32; i++) { for (long k = degrees[from + i]; k > 0; k--) { this.outDegree.addSample(i); } degrees[from + i] = 0; }
	}
	public final boolean checksDeadlock() { return this.checkDeadlock; }
	/** For tests: what {@link ModelChecker#doPeriodicWork()} does for temporal properties, after a certain number of states instead of a certain time. */
	public final void peek() {
		final boolean once = stla.spec.Run.PEEK < 0; this.peeked++;
		if ((once ? this.peeked != -stla.spec.Run.PEEK : this.peeked % stla.spec.Run.PEEK != 0) || !this.checkLiveness || this.tlc.errState != null) { return; }
		final boolean force = once || this.peeked / stla.spec.Run.PEEK % 2 == 0;
		int result = EC.NO_ERROR;
		try { if (force || this.tlc.liveCheck.doLiveCheck()) { result = this.tlc.liveCheck.check(this.tool.noDebug(), force); } } catch (final Exception e) { throw new IllegalStateException(e); }
		if (result != EC.NO_ERROR) { try { this.tlc.printSummary(false); } catch (final IOException e) { throw new IllegalStateException(e); } System.exit(EC.ExitStatus.errorConstantToExitStatus(result)); }
	}
	private int peeked;
	/** For `Store`: the first check of temporal properties shall come now, and whether it has not come yet. */
	public final void ask(final boolean on) { synchronized (this.tlc) { this.tlc.asked = on; this.tlc.notifyAll(); } }
	public final boolean asked() { return this.tlc.asked; }
	/** Where this worker stands between two states: for how many states it has counted 0, 1, ... new ones, how many next states it has found, and their highest level. */
	public final long[] here() {
		final long[] r = new long[34];
		for (final java.util.Map.Entry<Integer, Long> e : this.outDegree.getSamples().entrySet()) { r[e.getKey()] = e.getValue(); }
		r[32] = this.statesGenerated; r[33] = this.maxLevel; return r;
	}
	/** It never got any farther. */
	public final void back(final long[] here) {
		this.outDegree = new FixedSizedBucketStatistics(this.getName(), 32);
		for (int i = 0; i < 32; i++) { for (long k = here[i]; k > 0; k--) { this.outDegree.addSample(i); } }
		this.statesGenerated = here[32]; this.maxLevel = (int) here[33];
	}
	/** How many states were generated so far, the initial ones too. */
	public final long generated() { return this.tlc.getStatesGenerated(); }
	/** Whether all workers are there. While they are made, one after the other, nobody can ask how many states there are. */
	public final boolean ready() { for (final IWorker w : this.tlc.workers) { if (w == null) { return false; } } return true; }
	/** How many next states all workers have found. */
	public final long all() { long n = 0L; for (final IWorker w : this.tlc.workers) { n += ((Worker) w).getStatesGenerated(); } return n; }
	/** For how many states they have counted the new ones among the next states, and how many these are; -1 if some had too many for that. And the highest level of a new state. */
	public final long[] counted() {
		long n = 0L, sum = 0L, deep = 0L;
		for (final IWorker x : this.tlc.workers) { final Worker w = (Worker) x; deep = Math.max(deep, w.getMaxLevel()); for (final java.util.Map.Entry<Integer, Long> e : w.outDegree.getSamples().entrySet()) { n += e.getValue(); sum = sum < 0 || e.getKey() >= 31 ? -1L : sum + e.getKey() * e.getValue(); } }
		return new long[] {n, sum, deep};
	}
	/** With temporal properties: how large the next set of next states will be, in units of {@link #INITIAL_CAPACITY}. */
	public final int places() { return this.multiplier; }
	public final void places(final int n) { this.multiplier = n; }
	/** The next states of the present state that were found so far. */
	public final void successors(final SetOfStates next) { this.setOfStates = next; }
	/** What was written is in the file now, for those who read it. */
	public final synchronized void flush() throws IOException { this.raf.flush(); }

	/** sTLA+: the same for a next state outside of the constraints, in which the invariants and the implied actions hold. */
	public final void addOutside() { this.statesGenerated++; }

	private static class WrappingRuntimeException extends RuntimeException {

		private final Exception e;
		private final TLCState state;

		public WrappingRuntimeException(final Exception e, final TLCState state) {
			this.e = e;
			this.state = state;
		}
		
		public TLCState unwrapState() {
			return state;
		}

		public Exception unwrapExp() {
			return e;
		}
	}

	private final boolean isSeenState(final TLCState curState, final TLCState succState, final Action action)
			throws IOException {
		final long fp = succState.fingerPrint(tool);
		final boolean seen = this.compiled != null && this.compiled.stored() ? this.compiled.seen(fp, succState) : this.theFPSet.put(fp); // sTLA+: the store looks for the state itself
		// Write out succState when needed:
		this.allStateWriter.writeState(curState, succState, seen ? IStateWriter.IsSeen : IStateWriter.IsUnseen, action);
		if (!seen) {
			// Write succState to trace only if it satisfies the
			// model constraints. Do not enqueue it yet, but wait
			// for implied actions and invariants to be checked.
			// Those checks - if violated - will cause model checking
			// to terminate. Thus we cannot let concurrent workers start
			// exploring this new state. Conversely, the state has to
			// be in the trace in case either invariant or implied action
			// checks want to print the trace.
			this.writeState(curState, fp, succState);
			if (coverage) {	action.cm.incSecondary(); }
		}
		// For liveness checking:
		if (this.checkLiveness || mode == Mode.MC_DEBUG)
		{
			if (this.compiled == null || !this.compiled.counts()) { // sTLA+: else the store has them
			if (this.live != null) { this.live.saw(fp); }
			this.setOfStates.put(fp, succState, tool);
			}
		}
		return seen;
	}

	private final boolean doNextCheckInvariants(final TLCState curState, final TLCState succState) throws IOException, WorkerException, Exception {
		if (this.compiled != null && this.compiled.holds(succState, false)) { return false; } // sTLA+
        int k = 0;
		try
        {
			for (k = 0; k < this.tool.getInvariants().length; k++)
            {
                if (!tool.isValid(this.tool.getInvariants()[k], succState))
                {
                    // We get here because of invariant violation:
                	if (TLCGlobals.continuation) {
                        if (this.turns != null) { this.turns.prints(this.myGetId(), this.theFPSet.size() - this.squeue.size(), curState.getLevel() + 1); } // sTLA+
                        synchronized (this.tlc)
                        {
							this.goes(); // sTLA+
							MP.printError(EC.TLC_INVARIANT_VIOLATED_BEHAVIOR,
									this.tool.getInvNames()[k]);
							this.tlc.trace.printTrace(curState, succState);
							return false;
                        }
                	} else {
						return this.doNextSetErr(curState, succState, false,
								EC.TLC_INVARIANT_VIOLATED_BEHAVIOR, this.tool.getInvNames()[k]);
                	}
				}
			}
        } catch (Exception e)
        {
			this.exact(curState, succState, e, EC.TLC_INVARIANT_EVALUATION_FAILED, this.tool.getInvNames()[k]); // sTLA+
			this.tlc.doNextEvalFailed(curState, succState, EC.TLC_INVARIANT_EVALUATION_FAILED,
					this.tool.getInvNames()[k], e);
		}
		return false;
	}

	private final boolean doNextCheckImplied(final TLCState curState, final TLCState succState) throws IOException, WorkerException, Exception {
		if (this.compiled != null && this.compiled.holds(succState, true)) { return false; } // sTLA+
		int k = 0;
        try
        {
			for (k = 0; k < this.tool.getImpliedActions().length; k++)
            {
                if (!tool.isValid(this.tool.getImpliedActions()[k], curState, succState))
                {
                    // We get here because of implied-action violation:
                    if (TLCGlobals.continuation)
                    {
                        if (this.turns != null) { this.turns.prints(this.myGetId(), this.theFPSet.size() - this.squeue.size(), curState.getLevel() + 1); } // sTLA+
                        synchronized (this.tlc)
                        {
							this.goes(); // sTLA+
                            MP.printError(EC.TLC_ACTION_PROPERTY_VIOLATED_BEHAVIOR, this.tool
                                    .getImpliedActNames()[k]);
                            this.tlc.trace.printTrace(curState, succState);
							return false;
                       }
                    } else {
						return this.doNextSetErr(curState, succState, false,
								EC.TLC_ACTION_PROPERTY_VIOLATED_BEHAVIOR,
								this.tool.getImpliedActNames()[k]);
                	}
				}
			}
        } catch (Exception e)
        {
        	this.exact(curState, succState, e, EC.TLC_ACTION_PROPERTY_EVALUATION_FAILED, this.tool.getImpliedActNames()[k]); // sTLA+
        	this.tlc.doNextEvalFailed(curState, succState, EC.TLC_ACTION_PROPERTY_EVALUATION_FAILED,
					this.tool.getImpliedActNames()[k], e);
		}
        return false;
	}
	
	private boolean doNextSetErr(TLCState curState, TLCState succState, boolean keep, int ec, String param) throws IOException, WorkerException {
		this.others(null, curState); // sTLA+
		synchronized (this.tlc) {
			this.goes(); // sTLA+
			if (this.tool.hasAlias() && this.tool.getViewSpec() != null) { final stla.spec.Exact x = this.again(curState, succState, null, stla.spec.Exact.SHOWN); if (x != null && (succState == null || x.next != null)) { curState = x.state; if (succState != null) { x.next.uid = succState.uid; x.next.workerId = succState.workerId; succState = x.next; } } } // sTLA+: an ALIAS with a prime shows the last states as they are, see `stla.spec.Exact`
			final boolean isConsole = !this.tlc.done;
			final boolean doNextSetErr = this.tlc.doNextSetErr(curState, succState, keep, ec, param);

			// Invoke PostCondition
			doPostCondition(curState, succState, isConsole);
			
			return doNextSetErr;
		}
	}
	
	private boolean doNextSetErr(TLCState curState, TLCState succState, Action action) throws IOException, WorkerException {
		this.others(null, curState); // sTLA+
		synchronized (this.tlc) {
			this.goes(); // sTLA+
			final boolean isConsole = !this.tlc.done;
			final boolean doNextSetErr = this.tlc.doNextSetErr(curState, succState, action);

			// Invoke PostCondition
			doPostCondition(curState, succState, isConsole);

			return doNextSetErr;
		}
	}
	
	private final void doPostCondition(TLCState curState, TLCState succState, final boolean isConsole) throws IOException {
		if (stla.spec.Exact.unnoticed(this.tool, isConsole)) { return; } // sTLA+: nobody asks for this trace, and nobody notices that it isn't made
		final LinkedList<TLCStateInfo> trace = new LinkedList<>();
		if (curState.isInitial() && succState == null) {
			// Prevents calling tool.getState(initial, initial) in the next else-if branch.
			trace.add(tool.getState(curState.fingerPrint()));
		} else if (succState == null) {
			trace.addAll(Arrays.asList(tlc.getTraceInfo(curState)));
			trace.add(tool.getState(curState, trace.getLast().state));
		} else if (succState.allAssigned() && succState.workerId == Short.MAX_VALUE) {
			if (curState.isInitial()) {
		        // Handle case where successor is fully assigned but not in the model because
		    	// of an action- or state-constraint.
				trace.add(tool.getState(curState.fingerPrint()));
				trace.add(tool.getState(succState, curState));
			} else {
				// succState is not in the model because of an action- or state-constraint.
				// Therefore, calling tlc.getTraceInfo(succState) would throw a NPE.
				trace.addAll(Arrays.asList(tlc.getTraceInfo(curState)));
				trace.add(tool.getState(curState, trace.getLast().state));
				trace.add(tool.getState(succState, curState));
			}
		} else {
			trace.addAll(Arrays.asList(tlc.getTraceInfo(succState)));
			trace.add(tool.getState(succState, curState));
		}
        
		// Evaluate the ALIAS on the actions (pairs of states) of the trace before the
        // trace is wrapped in a CounterExample below (ALIAS won't be evaluated on a
        // trace of length 1, i.e., just an initial state).
        // Evaluating the ALIAS e.g. gives users a way to format a counterexample that
        // is serialized into some custom format such as JSON with TLC's `-dumptrace`,
        // *without* a) implementing their own `-dumptrace` exporter (see e.g. _JsonTrace.tla),
        // while b) having the expressiveness of action- as opposed to state-level formulas.
        for (int i = 0; i < trace.size(); i++) {
                final TLCStateInfo s = trace.get(i);
                final TLCStateInfo t = i + 1< trace.size() ? trace.get(i+1) : s;
                final TLCStateInfo alias = tool.evalAlias(s, t.getOriginalState());
                trace.set(i, alias);
        }
        
        tool.checkPostConditionWithCounterExample(new CounterExample(trace, isConsole));
	}
}
