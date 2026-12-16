package com.acromere.zerra.javafx;

import com.acromere.util.OperatingSystem;
import com.acromere.util.ThreadUtil;
import javafx.application.Platform;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Transform;
import javafx.stage.Stage;
import javafx.stage.Window;
import lombok.CustomLog;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Utility methods for interacting with the JavaFX platform thread.
 *
 * <p>{@code Fx} centralizes access to the JavaFX application thread,
 * providing helpers to start the platform, run work on the FX thread
 * (synchronously or as a fallback on the current thread when running
 * headless), wait for the FX thread to quiesce, and perform common
 * scene-graph lookups such as finding the owning stage or window of an
 * event source.</p>
 */
@CustomLog
public class Fx {

	/**
	 * An empty {@link Bounds} of zero size at the origin.
	 */
	public static final Bounds EMPTY_BOUNDS = new BoundingBox( 0, 0, 0, 0, 0, 0 );

	/**
	 * An identity {@link Transform} that maps every point to itself.
	 */
	public static final Transform IDENTITY_TRANSFORM = new Affine();

	/**
	 * The stability wait timeout for some operations. Common values are:
	 * <pre>
	 * 100 - GitHub Actions, Mintbox Mini
	 *  | Slower computers
	 *  |
	 *  | Faster computers
	 * 20 - AMD Threadripper, Intel i9</pre>
	 */
	public static final int STABILITY_TIMEOUT;

	static {
		if( OperatingSystem.isMac() ) {
			STABILITY_TIMEOUT = 70;
		} else {
			STABILITY_TIMEOUT = 50;
		}
	}

	/**
	 * Prevents instantiation of this utility class.
	 */
	private Fx() {}

	/**
	 * Start the JavaFX platform. If the platform is already started, the
	 * call is a no-op.
	 */
	public static void startup() {
		try {
			log.atDebug().log( "Starting FX Platform..." );
			Platform.startup( () -> log.atConfig().log( "FX Platform started!" ) );
		} catch( IllegalStateException exception ) {
			log.atConfig().log( "FX Platform already started!" );
		}
	}

	/**
	 * Convenience method to run a Runnable asynchronously on the FX thread.
	 *
	 * @param runnable The runnable to execute
	 */
	public static void run( Runnable runnable ) {
		Platform.runLater( runnable );
	}

	/**
	 * Convenience method to run a Runnable on the FX thread if the calling thread
	 * is the FX thread. This is helpful when more UI code is intentionally needed
	 * to be run on the FX thread.
	 *
	 * @param runnable The runnable to execute
	 */
	public static void runFxSync( Runnable runnable ) {
		affirmOnFxThread();
		runnable.run();
	}

	/**
	 * Convenience method to run a Runnable on the FX thread if FX is available.
	 * If not, run the Runnable on the current thread with the assumption that FX
	 * is not available, and we are running headless.
	 * <p/>
	 * If the calling thread is already the FX thread, then this method simply
	 * executes the runnable. If FX is running, it will delegate execution of the
	 * runnable to the FX thread. If FX is not running, it will execute the
	 * runnable on the current thread.
	 *
	 * @param runnable The runnable to execute
	 */
	public static void onFxOrHeadless( Runnable runnable ) {
		if( isFxThread() ) {
			runnable.run();
		} else {
			try {
				Platform.runLater( runnable );
			} catch( IllegalStateException exception ) {
				runnable.run();
			}
		}
	}

	/**
	 * Convenience method to run Callable on the FX thread and return the result.
	 *
	 * @param callable The callable to execute
	 * @param <T> The type of the result
	 * @return The result of the callable
	 */
	public static <T> T call( Callable<T> callable ) throws Exception {
		AtomicReference<T> reference = new AtomicReference<>();
		AtomicReference<Exception> exceptionReference = new AtomicReference<>();
		run( () -> {
			try {
				reference.set( callable.call() );
			} catch( Exception exception ) {
				exceptionReference.set( exception );
			}
		} );
		Fx.waitForDangerously( 1, TimeUnit.SECONDS );
		if( exceptionReference.get() != null ) throw exceptionReference.get();
		return reference.get();
	}

	/**
	 * @return {@code true} if the JavaFX platform is running
	 */
	public static boolean isRunning() {
		try {
			Platform.runLater( () -> {} );
			return true;
		} catch( Exception | Error throwable ) {
			return false;
		}
	}

	/**
	 * @return {@code true} if the calling thread is the JavaFX application thread
	 */
	public static boolean isFxThread() {
		return Platform.isFxApplicationThread();
	}

	/**
	 * Throw if the calling thread is not the JavaFX application thread.
	 *
	 * @throws IllegalStateException if not on the FX thread
	 */
	public static void affirmOnFxThread() {
		if( !isFxThread() ) throw new IllegalStateException( "Not on FX thread; thread=" + Thread.currentThread().getName() );
	}

	/**
	 * Get the {@link Stage} that owns the source of the event.
	 *
	 * @param event The mouse event
	 * @return The stage that owns the event source
	 */
	public static Stage getStage( MouseEvent event ) {
		return (Stage)getWindow( event );
	}

	/**
	 * Get the {@link Window} that owns the source of the event.
	 *
	 * @param event The mouse event
	 * @return The window that owns the event source
	 */
	public static Window getWindow( MouseEvent event ) {
		return ((Node)event.getSource()).getScene().getWindow();
	}

	/**
	 * Wait for the JavaFX thread to complete its current work, using
	 * milliseconds as the time unit.
	 *
	 * @param timeout The maximum time to wait in milliseconds
	 * @throws TimeoutException if the wait times out
	 * @throws InterruptedException if the wait is interrupted
	 */
	public static void waitFor( long timeout ) throws TimeoutException, InterruptedException {
		waitFor( timeout, TimeUnit.MILLISECONDS );
	}

	/**
	 * Wait for the JavaFX thread to complete its current work.
	 *
	 * @param count The time count
	 * @param unit The time unit
	 * @throws TimeoutException if the wait times out
	 * @throws InterruptedException if the wait is interrupted
	 */
	public static void waitFor( long count, TimeUnit unit ) throws TimeoutException, InterruptedException {
		doWaitFor( count, unit );
	}

	/**
	 * Wait for the JavaFX thread and a configured stability buffer to
	 * complete.
	 *
	 * @param timeout The maximum time to wait in milliseconds
	 * @throws TimeoutException if the wait times out
	 * @throws InterruptedException if the wait is interrupted
	 */
	public static void waitForStability( long timeout ) throws TimeoutException, InterruptedException {
		waitForStability( timeout, STABILITY_TIMEOUT );
	}

	/**
	 * Wait for the JavaFX thread and a configured stability buffer to
	 * complete.
	 *
	 * @param timeout The maximum time to wait
	 * @param unit The time unit for the maximum wait
	 * @throws TimeoutException if the wait times out
	 * @throws InterruptedException if the wait is interrupted
	 */
	public static void waitForStability( long timeout, TimeUnit unit ) throws TimeoutException, InterruptedException {
		waitForStability( timeout, unit, STABILITY_TIMEOUT );
	}

	/**
	 * After experimentation, particularly with tab panes, it appears that there
	 * are other threads in the system that are not the FX platform thread doing
	 * work. This method waits for the FX thread to complete and then waits
	 * for a specified amount of time to allow these other threads to complete.
	 *
	 * @param timeout The maximum time to wait for the FX thread to complete.
	 * @param buffer The amount of time to wait after the FX thread completes.
	 */
	public static void waitForStability( long timeout, long buffer ) throws TimeoutException, InterruptedException {
		waitForStability( timeout, TimeUnit.MILLISECONDS, buffer );
	}

	/**
	 * Wait for the JavaFX thread to complete, then wait for the buffer so
	 * that other background threads can finish their work.
	 *
	 * @param timeout The maximum time to wait for the FX thread to complete
	 * @param unit The time unit for the maximum wait
	 * @param buffer The amount of time to wait after the FX thread completes
	 * @throws TimeoutException if the wait times out
	 * @throws InterruptedException if the wait is interrupted
	 */
	public static void waitForStability( long timeout, TimeUnit unit, long buffer ) throws TimeoutException, InterruptedException {
		// Wait just a bit of time before submitting the FX wait token
		ThreadUtil.pause( 10, TimeUnit.MILLISECONDS );

		for( int index = 0; index < 10; index++ ) {
			// Yield and pause for other threads while doing FX work
			Thread.yield();
			ThreadUtil.pause( 1, TimeUnit.MILLISECONDS );

			// Submit the FX wait token
			waitFor( timeout, unit );
		}
	}

	/**
	 * Wait for the FX thread, ignoring any exceptions.
	 *
	 * @param timeout The number of milliseconds to wait
	 */
	public static void waitForDangerously( long timeout ) {
		waitForDangerously( timeout, TimeUnit.MILLISECONDS );
	}

	/**
	 * Wait for the FX thread, ignoring any exceptions.
	 *
	 * @param count The time unit count
	 * @param unit The time unit
	 */
	public static void waitForDangerously( long count, TimeUnit unit ) {
		try {
			doWaitFor( count, unit );
		} catch( InterruptedException exception ) {
			Thread.currentThread().interrupt();
		} catch( TimeoutException ignore ) {
			// Intentionally ignore exception
		}
	}

	private static void doWaitFor( long timeout, TimeUnit unit ) throws TimeoutException, InterruptedException {
		if( Fx.isFxThread() ) throw new IllegalStateException( "Attempt to wait on FX thread from FX thread" );

		CountDownLatch latch = new CountDownLatch( 1 );
		Fx.run( latch::countDown );
		if( !latch.await( timeout, unit ) ) throw new TimeoutException( "Timeout waiting for FX" );
	}

}
