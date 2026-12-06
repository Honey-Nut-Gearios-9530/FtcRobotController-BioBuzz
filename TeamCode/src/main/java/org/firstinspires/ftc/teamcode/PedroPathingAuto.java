package org.firstinspires.ftc.teamcode;

import static com.pedropathing.api.Paths.line;
import static com.pedropathing.ivy.commands.Commands.waitMs;
import static com.pedropathing.ivy.groups.Groups.sequential;
import static com.pedropathing.ivy.pedro.PedroCommands.follow;
import static com.pedropathing.ivy.pedro.PedroCommands.hold;

import com.pedropathing.follower.Follower;
import com.pedropathing.ivy.Command;
import com.pedropathing.ivy.Scheduler;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.teamcode.pedro.Constants;

@Autonomous(name = "PedroPathing/Ivy (Autonomous)", group = "Auto")
public class PedroPathingAuto extends OpMode {

    // simply put:
    // ivy plans stuff out and schedules it
    // pedro pathing just actually handles the pathing and driving

    // same height of zero unless playing at an incline
    // dont edit these values unless you know
    private static final double START_X  = 8,  START_Y  = 60, START_H = 0;

    private static final double HIVE_X = 48, HIVE_Y = 20;

    private static final double SHOOT_X = 13, SHOOT_Y = 60;
    private static final double SHOOT_H = Math.toDegrees(Math.atan2(HIVE_Y - SHOOT_Y, HIVE_X - SHOOT_X));  // about -49deg, turns right to face the hive

    private static final double GARDEN_START_X = 9, GARDEN_START_Y = 53;
    private static final double GARDEN_END_X   = 9, GARDEN_END_Y   = 74;
    private static final double GARDEN_H = 90;

    private static final double PARK_X = 71, PARK_Y = 74, PARK_H = 0;

    private static final double LAUNCH_TIMEOUT_MS = 3000; // max time per volley of 4 pollen, can be adjusted
    private static final double PATH_TIMEOUT_MS   = 4000; // path timeout
    private static final double SETTLE_TIMEOUT_MS = 750;  // max time to wait for a turn to finish

    private static final double LAUNCHER_POWER = 1.0;   // TODO: this is hard-coded, so becomes less overtime as battery wears out
    private static final double INTAKE_POWER   = -1.0;  // from teleop. negative means it should pull pollen in
    private static final double SPINUP_MS      = 1000;  // let the launcher reach speed before feeding pollen into it

    private Follower follower;
    private boolean isRed = false;

    private DcMotorEx turretX;
    private DcMotorEx intake;
    private DcMotorEx launcher;
    private final ElapsedTime launchTimer = new ElapsedTime();

    @Override
    public void init() {
        // clear ivy's scheduler
        Scheduler.reset();
        follower = Constants.create(hardwareMap);

        turretX  = hardwareMap.get(DcMotorEx.class, "turretX");
        intake   = hardwareMap.get(DcMotorEx.class, "intake");
        launcher = hardwareMap.get(DcMotorEx.class, "launcher");

        turretX.setDirection(DcMotorSimple.Direction.FORWARD);
        intake.setDirection(DcMotorSimple.Direction.FORWARD);
        launcher.setDirection(DcMotorSimple.Direction.FORWARD);

        for (DcMotorEx motor : new DcMotorEx[]{turretX, intake, launcher}) {
            motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        turretX.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        launcher.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);

        turretX.setPower(0);
        intake.setPower(0);
        launcher.setPower(0);
    }

    @Override
    public void init_loop() {
        if (gamepad1.x) {
            isRed = false;
        }
        if (gamepad1.b) {
            isRed = true;
        }
        //use ternary if possible
        telemetry.addData("Alliance", isRed ? "RED" : "BLUE");
        telemetry.addData("Change with", "X = blue, B = red");
        telemetry.update();
    }

    @Override
    public void start() {
        // load the variables as actual poses, using fieldPose to check if we're blue or red
        Pose startPose       = fieldPose(START_X, START_Y, START_H);
        Pose offWallPose     = fieldPose(SHOOT_X, SHOOT_Y, START_H); // still facing forward
        Pose shootPose       = fieldPose(SHOOT_X, SHOOT_Y, SHOOT_H); // facing the hive
        Pose turnLeftPose    = fieldPose(SHOOT_X, SHOOT_Y, GARDEN_H); // parallel to the wall
        Pose gardenStartPose = fieldPose(GARDEN_START_X, GARDEN_START_Y, GARDEN_H);
        Pose gardenEndPose   = fieldPose(GARDEN_END_X, GARDEN_END_Y, GARDEN_H);
        Pose parkPose        = fieldPose(PARK_X, PARK_Y, PARK_H);

        Path offWall     = line(startPose, offWallPose).constant(heading(START_H));
        Path toGarden    = line(turnLeftPose, gardenStartPose).constant(heading(GARDEN_H));
        Path sweepGarden = line(gardenStartPose, gardenEndPose).constant(heading(GARDEN_H));
        Path backToShoot = line(gardenEndPose, shootPose).constant(heading(SHOOT_H));
        Path toPark      = line(shootPose, parkPose).constant(heading(PARK_H));

        follower.setPose(startPose);

        // main auto sequence
        Command auto = sequential(
                // step 2: drive straight off the wall, then turn right in place to face the hive
                follow(follower, offWall).raceWith(waitMs(PATH_TIMEOUT_MS)),
                hold(follower, shootPose),
                settle(shootPose),

                // step 3: shoot the 4 preloaded pollen
                launch().raceWith(waitMs(LAUNCH_TIMEOUT_MS)),

                // step 4: turn left in place until parallel to the wall, then line up with the garden
                hold(follower, turnLeftPose),
                settle(turnLeftPose),
                follow(follower, toGarden).raceWith(waitMs(PATH_TIMEOUT_MS)),

                // step 5: sweep along the garden wall with the intake running
                follow(follower, sweepGarden).raceWith(intake(), waitMs(PATH_TIMEOUT_MS)),

                // step 6: back to the shooting spot, facing the hive
                follow(follower, backToShoot).raceWith(waitMs(PATH_TIMEOUT_MS)),
                hold(follower, shootPose),
                settle(shootPose),

                // step 7: shoot the 4 garden pollen
                launch().raceWith(waitMs(LAUNCH_TIMEOUT_MS)),

                // step 8: drive to the loading zone and stay there
                follow(follower, toPark).raceWith(waitMs(PATH_TIMEOUT_MS)),
                hold(follower, parkPose)
        );

        Scheduler.schedule(auto);
    }

    @Override
    public void loop() {
        follower.update(); // pedro pathing needs this every loop apparently
        Scheduler.execute(); // run whatever Ivy command is active

        telemetry.addData("Alliance", isRed ? "RED" : "BLUE");
        telemetry.addData("Pose", follower.pose());
        telemetry.update();
    }

    @Override
    public void stop() {
        Scheduler.reset();
        stopLauncher();
        stopIntake();
        if (turretX != null) turretX.setPower(0);
    }

    // this is an ivy command to shoot one volley:
    // spin the launcher up, then after spinup_ms run the intake to feed the pollen into it
    // launcher can be stopped 2 ways: when finished by launcherEmpty boolean, like here, or can just be interrupted by the timeout (the raceWith in start())
    // if launcherEmpty() counts shots, reset the count in setStart so the second volley starts from zero
    private Command launch() {
        return Command.build()
                .setStart(() -> {
                    launchTimer.reset();
                    startLauncher();
                })
                .setExecute(() -> {
                    if (launchTimer.milliseconds() >= SPINUP_MS) {
                        startIntake(); // feed pollen into the spinning launcher
                    }
                })
                .setDone(this::launcherEmpty)
                .setEnd(endCondition -> {
                    stopIntake();
                    stopLauncher();
                });
    }

    // wait until the robot is actually pointing at the target heading
    private Command settle(Pose target) {
        return Command.build()
                .setDone(() -> Math.abs(AngleUnit.normalizeRadians(
                        follower.pose().heading() - target.heading())) < Math.toRadians(3))
                .raceWith(waitMs(SETTLE_TIMEOUT_MS));
    }

    // run the intake until whatever its raced with ends
    private Command intake() {
        return Command.build()
                .setStart(this::startIntake)
                .setEnd(endCondition -> stopIntake());
    }

    // mirror blue coordinates across the field's center line for red
    private Pose fieldPose(double x, double y, double headingDeg) {
        if (isRed) {
            x = 144 - x;
        }
        return new Pose(x, y, heading(headingDeg));
    }

    // for heading
    private double heading(double headingDeg) {
        return Math.toRadians(isRed ? 180 - headingDeg : headingDeg);
    }

    private void startLauncher() {
        launcher.setPower(LAUNCHER_POWER);
    }
    private void stopLauncher()  {
        if (launcher != null) launcher.setPower(0);
    }
    private boolean launcherEmpty() {
	    // TODO: we need sensor to tell when all 4 pollen are gone,
	    // so every volley just runs the full LAUNCH_TIMEOUT_MS
	    return false;
    }

    private void startIntake() {
        intake.setPower(INTAKE_POWER);
    }
    private void stopIntake() {
        if (intake != null) intake.setPower(0);
    }
}
