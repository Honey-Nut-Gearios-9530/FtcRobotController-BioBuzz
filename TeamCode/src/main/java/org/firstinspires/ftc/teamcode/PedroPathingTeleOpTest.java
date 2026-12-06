package org.firstinspires.ftc.teamcode;

//import static com.pedropathing.follower.ManualDrive.*;
import com.pedropathing.api.PoseFactory;
import com.pedropathing.follower.Follower;
import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.teamcode.pedro.Constants;

import com.pedropathing.drivetrain.DrivePowers;
import com.pedropathing.follower.ManualDrive;

@TeleOp(name = "PedroPathing TeleOp Test", group = "Iterative OpMode")
public class PedroPathingTeleOpTest extends OpMode {
    Follower follower;
    PoseFactory p = PoseFactory.degrees();
    Pose startPose = p.of(0,0,0);

    private static final double LAUNCHER_POWER_STEP = 0.1;
    
    private DcMotorEx turretX;
//    private DcMotorEx transfer;
    private DcMotorEx intake;
    private DcMotorEx launcher;
//    private final ElapsedTime runtime = new ElapsedTime();
//
//    private DcMotorEx backLeftMotor;
//    private DcMotorEx backRightMotor;
//    private DcMotorEx frontLeftMotor;
//    private DcMotorEx frontRightMotor;


    @Override
    public void init() {
        follower = Constants.create(hardwareMap);
        follower.setPose(startPose);// TODO: this should be changed to take the last position of the robot form otonomus mode once that is implemented

        turretX = hardwareMap.get(DcMotorEx.class, "turretX");
//        transfer = hardwareMap.get(DcMotorEx.class, "transfer");
        intake = hardwareMap.get(DcMotorEx.class, "intake");
        launcher = hardwareMap.get(DcMotorEx.class, "launcher");

        turretX.setDirection(DcMotorSimple.Direction.FORWARD);
//        transfer.setDirection(DcMotorSimple.Direction.FORWARD);
        intake.setDirection(DcMotorSimple.Direction.FORWARD);
        launcher.setDirection(DcMotorSimple.Direction.FORWARD);

        follower.update();
        DcMotorEx[] turret = new DcMotorEx[]{turretX, intake, launcher};
        for (DcMotorEx motor : turret) {
//            this is the old breaking system.
            motor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
            motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
//            motor.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        }
    }

//    @Override
//    public void start() {
//        runtime.reset();
//    }
double launcherPower = 1.0;
int a = 0;
    @Override
    public void loop() {
        if (a==0){
            ManualDrive.driveOrHold(
                    follower,
                    -gamepad1.left_stick_y,
                    -gamepad1.left_stick_x,
                    -gamepad1.right_stick_x
            );
            follower.update();
            if (gamepad1.a){
                a ++;
            }
        }
        if (a == 1) {
            DrivePowers powers = ManualDrive.fieldCentric(
                    -gamepad1.left_stick_y,
                    -gamepad1.left_stick_x,
                    -gamepad1.right_stick_x,
                    follower.pose().heading()
            );
            ManualDrive.driveOrHold(follower, powers);
            follower.update();
            telemetry.addData("heading", follower.pose().heading());
            if (gamepad1.x){
                follower.setPose(startPose);// this is temporary i nead to change this later.
            }
            if (gamepad1.b){
                a --;
            }
        }
        double powerTurretX = gamepad1.left_trigger-gamepad1.right_trigger;// this is for turning the turret
        turretX.setPower(powerTurretX/4);
        if (gamepad1.y){
            intake.setPower(-1.0);
        }else{
            intake.setPower(0);
        }
        if (gamepad1.dpadLeftWasPressed()){
            if (launcherPower <= 1){
                launcherPower += LAUNCHER_POWER_STEP;
                if (launcher.getPower()>0){
                    launcher.setPower(launcherPower);
                }
            }
        }
        if (gamepad1.dpadRightWasPressed()){
            if (launcherPower >= 0){
                launcherPower -= LAUNCHER_POWER_STEP;
                if (launcher.getPower()>0){
                    launcher.setPower(launcherPower);
                }
            }
        }
        if (launcherPower<0){
            launcherPower=0;
        }
        if (gamepad1.leftBumperWasPressed()){
            launcher.setPower(launcherPower);
        }
        if(gamepad1.rightBumperWasPressed()){
            launcher.setPower(0);
        }
        telemetry.addData("launcher power:", launcherPower);
        telemetry.update();
    }
}
