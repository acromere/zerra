package com.acromere.zerra.javafx;

import javafx.application.Application;
import javafx.stage.Stage;

import java.util.concurrent.TimeoutException;

/**
 * A JavaFX {@link Application} subclass used to start the platform from
 * test or utility code.
 *
 * <p>{@code FxStarter} launches the JavaFX runtime on a background
 * thread and blocks the caller until the platform is started, a start
 * failure is captured, or a timeout elapses.</p>
 */
public final class FxStarter extends Application {

	private final static Object startLock = new Object();

	private static Throwable throwable;

	private static boolean started;

	/**
	 * Construct a starter.
	 */
	public FxStarter() {}

	/**
	 * Mark the platform started when the JavaFX application starts.
	 *
	 * @param primaryStage The primary stage
	 */
	@Override
	public void start( Stage primaryStage ) {
		setStarted();
	}

	/**
	 * Launch the JavaFX platform on a background thread and block until it
	 * is started or a timeout elapses.
	 *
	 * @param timeout The maximum time to wait for startup, in milliseconds
	 * @throws RuntimeException if startup fails or times out
	 */
	public static void startAndWait( long timeout ) throws RuntimeException {
		long limit = System.currentTimeMillis() + timeout;

		synchronized( startLock ) {
			if( started ) return;

			new Thread( () -> {
				try {
					FxStarter.launch();
				} catch( IllegalStateException exception ) {
					// Platform was already started by a different class
					setStarted();
				} catch( Throwable throwable ) {
					FxStarter.throwable = throwable;
				}
			} ).start();

			while( !started && throwable == null ) {
				try {
					startLock.wait( timeout );
					if( System.currentTimeMillis() >= limit && throwable == null && !started ) {
						throw new RuntimeException( new TimeoutException( "FX platform start timeout after " + timeout + " ms" ) );
					}
				} catch( Throwable throwable ) {
					FxStarter.throwable = throwable;
				}
			}

			if( throwable != null ) throw new RuntimeException( throwable );
		}
	}

	private static void setStarted( ) {
		synchronized( startLock ) {
			FxStarter.started = true;
			startLock.notifyAll();
		}
	}

}
