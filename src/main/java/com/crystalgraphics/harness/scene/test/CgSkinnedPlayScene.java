package com.crystalgraphics.harness.scene.test;


import com.crystalgraphics.render.view.CgView;
import com.crystalgraphics.render.scene.component.CgPostVolume;
import com.crystalgraphics.api.material.CgMaterialInstance;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.api.material.CgMaterialDefinition;
import com.crystalgraphics.asset.load.CgAssetMounts;
import com.crystalgraphics.render.precache.CgPipelinePrecache;
import com.crystalgraphics.world.actor.kit.CgKitActor;
import com.crystalgraphics.world.actor.kit.CgKitActorFile;
import com.crystalgraphics.world.actor.kit.CgKitAssets;
import com.crystalgraphics.world.actor.kit.CgKitModels;
import com.crystalgraphics.animation.CgAnimInstance;
import com.crystalgraphics.loading.CgLoadingProcess;
import com.crystalgraphics.loading.CgLoadingScreen;
import com.crystalgraphics.loading.task.CgLoadPlan;
import com.crystalgraphics.loading.task.CgLoadTask;
import com.crystalgraphics.animation.CgAnimation;
import com.crystalgraphics.animation.graph.CgAnimGraph;
import com.crystalgraphics.animation.graph.CgAnimSlot;
import com.crystalgraphics.animation.graph.CgBlendMask;
import com.crystalgraphics.animation.graph.CgCachedPoseNode;
import com.crystalgraphics.animation.graph.CgLayeredBlendNode;
import com.crystalgraphics.animation.graph.CgRefPoseNode;
import com.crystalgraphics.animation.graph.CgSlotNode;
import com.crystalgraphics.api.animation.CgAnimSequence;
import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.mesh.CgMeshLoader;
import com.crystalgraphics.api.mesh.CgSkeletalMesh;
import com.crystalgraphics.asset.codec.CgAssetYaml;
import com.crystalgraphics.media.audio.CgAudioEngine;
import com.crystalgraphics.camera.CgCameraPose;
import com.crystalgraphics.camera.CgCameraSystem;
import com.crystalgraphics.frame.CgTickFunction;
import com.crystalgraphics.frame.CgTickGroup;
import com.crystalgraphics.frame.CgWorld;
import com.crystalgraphics.vfx.CgVfxEffect;
import com.crystalgraphics.vfx.system.CgVfxSystemInstance;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.camera.Camera3D;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.config.RuntimeServices;
import com.crystalgraphics.object.value.CgQuantity;
import com.crystalgraphics.object.value.CgUnits;
import com.crystalgraphics.platform.input.CgKeyCodes;
import com.crystalgraphics.platform.input.CgSystemInput;
import com.crystalgraphics.render.post.CgOutline;
import com.crystalgraphics.render.stage.CgDirectionalLights;


import com.crystalgraphics.render.scene.component.CgSkeletalMeshComponent;
import com.crystalgraphics.render.post.settings.CgPostSettings;
import com.crystalgraphics.sequence.definition.CgSequenceDefinition;
import com.crystalgraphics.sequence.CgSequencePlayer;
import com.crystalgraphics.sequence.binding.CgMaterialParameters;
import com.crystalgraphics.platform.CgPlatform;
import com.crystalgraphics.platform.world.CgBoxSink;
import com.crystalgraphics.platform.world.CgEntityQuery;
import com.crystalgraphics.platform.world.CgLevels;
import com.crystalgraphics.platform.world.CgWorldQuery;
import java.util.function.IntConsumer;
import com.crystalgraphics.world.actor.CgEntity;
import com.crystalgraphics.world.actor.CgEntityActor;
import com.crystalgraphics.net.object.CgNetEntities;
import com.crystalgraphics.world.actor.CgEntityActors;
import com.crystalgraphics.sequence.binding.CgSequenceRole;
import com.crystalgraphics.sequence.animation.CgSequenceSkeletal;
import com.crystalgraphics.sequence.CgSequencer;
import com.crystalgraphics.shape.bounds.CgAABB;
import com.crystalgraphics.vfx.CgVfx;
import com.crystalgraphics.vfx.CgVfxOwner;
import com.crystalgraphics.vfx.look.CgVfxKitLook;
import com.crystalgraphics.vfx.system.CgVfxSequencer;
import com.crystalgraphics.cue.CgCueManager;
import com.crystalgraphics.world.CgAttachment;
import org.joml.Quaternionf;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import com.crystalgraphics.job.CgJob;
import com.crystalgraphics.job.reply.CgReply;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Skinned meshes playing their clips, to look at and play with: Kakarot's Goku and his move clips, and Kurama with
 * his. Each is a skeletal mesh component of the client scene, its {@link CgAnimInstance} posed by {@link CgAnimation}
 * in {@code POSE}, drawn skinned on the GPU.
 *
 * <ul>
 *   <li>Tab picks Goku or Kurama; N and B its next and previous clip, cross-fading over 0.25 s.</li>
 *   <li>P pauses and plays; {@code ,} and {@code .} step a frame back and on (a seek: the pose playing reaches);
 *       U and I play slower and faster; R restarts the clip.</li>
 *   <li>K on Goku plays Kakarot's Kamehameha: the kit's charge and shot montages played through the client world's
 *       {@link CgSequencer}, Goku their caster, their clips on his montage slot and their systems on his sockets, each on
 *       its tick. K charges (the loop held), K again fires (the shot's loop held), K again ends the shot.</li>
 *   <li>{@code crystalgraphics.harness.skinned.goku} (the kit's {@code Cpl001p1c01s1.glb}) and {@code .goku.clips}
 *       (its {@code ANM/cpl/C001A/BTL/SKL} folder); {@code .kurama} (NSUNS4's {@code 5nrvbod2.glb}). One that is
 *       missing is left out.</li>
 * </ul>
 */
public class CgSkinnedPlayScene implements InteractiveSceneLifecycle, CgSystemInput.Keyboard {

    private static final Logger LOGGER = LogManager.getLogger(CgSkinnedPlayScene.class);
    private static final CgVfxOwner VFX = CgVfx.owner("harness");
    private static final String KIT_ROOT = "plan/crystalgraphics/vfx-aaa/local/examples/kakarot_kit/";
    private static final String KIT = KIT_ROOT + "models/Art/";
    private static final String KIT_NAMESPACE = "kakarot_kit";
    /** The engine's own kit holding Goku's body, as the animation demo mounts it: his mesh, prefab, outline and clips. */
    private static final String GOKU_KIT = "gokukit";
    private static final float FADE = 0.25f, FRAME = 1f / 30f;
    /** Kakarot's face layer (AB_C000): FacialSlot over facialbase. */
    private static final String FACE_SLOT = "FacialSlot", FACE_BRANCH = "facialbase";
    /** Where the viewer's clip and face play: under the move's slots, as an idle and a face montage under a move. */
    private static final String VIEWER_SLOT = "Viewer", VIEWER_FACE_SLOT = "ViewerFace";
    /** Seconds of timeline the blinks are laid over; the face loops alone after. */
    private static final double BLINKS_FOR = 600.0;
    private static final long BLINK_SEED = 0x6B616B61L;
    /** K's Kamehameha: the kit's charge and shot montages, sequences; the shot's loop ends at its {@code End} section. */
    private static final String CHARGE ="kakarot_kit:Blueprints/Character/C001A/BTL/SKL/AM_C001A_S_SKL001_01",
            SHOT = "kakarot_kit:Blueprints/Character/C001A/BTL/SKL/AM_C001A_S_SKL001_02", SHOT_END = "End";
    /** X's cut: the Kamehameha's cinematic montage, its face picked by Goku's form (SQ8). */
    private static final String CUT = "kakarot_kit:Blueprints/Character/C001A/BTL/SKL/AM_C001A_S_SKL001_Cut";
    /** The cut's camera animation: what its {@code camera_animation} section plays on the viewer's camera. */
    private static final String CUT_CAMERA = "kakarot_kit:Art/ANM/cpl/C001A/BTL/SKL/C001A_S_SKL001_Cam";
    /** The beams the shot and the cut fire: their AnimNotify_SpawnProjectileBeam's Projectile, each a cue. */
    private static final String BEAM = "kakarot_kit:Blueprints/Character/C001A/BTL/SKL/BP_Projectile_C001A_S_SKL001",
            BEAM_CUT = BEAM + "_Cut";
    /** K's and X's darkening: the Kamehameha's action defaults (KakarotSkillDarken) and the material they play. */
    private static final String SKILL_ACTION = "roles/Blueprints/Character/C001A/BTL/SKL/BP_C001A_S_SKL001_Action.action.yaml",
            SKILL_DARKEN = "kakarot_kit:MasterMaterials/AT_Materials/PE_DarkenInTheGround";
    /** The namespace the kit's materials name their shading models by ({@code kakarot:cell_tone}). */
    private static final String SHADING = "kakarot";
    private static final String BATTLE_OUTLINE = "kakarot_kit:Renderer/BattleOutline";
    /** The clip Goku starts on, the animation demo's: his field idle. */
    private static final String GOKU_IDLE = "C001A_FLD_Stand_V01_03LP";
    private static final float[] RATES = {0.1f, 0.25f, 0.5f, 1f, 1.5f, 2f};

    /**
     * One fighter: the actor of a fake entity ({@link Fighters}), its skinned mesh riding the actor's root, its clips and
     * the one playing; a sequence's role, its clips by their id's last segment and its materials' parameters by name.
     */
    private static final class Actor extends CgEntityActor implements CgSequenceRole, CgSequenceSkeletal {
        final String name;
        /** Its fake entity's id and type. */
        final int id;
        final String type;
        final CgSkeletalMesh mesh;
        final List<CgAnimSequence> clips;
        /** What it is drawn in until its kit materials are ready. */
        final CgMaterial plain;
        /** Its skinned mesh, made as its entity enters; the instance posing it; its materials' parameters for sequences. */
        CgSkeletalMeshComponent body;
        CgAnimInstance instance;
        CgMaterialParameters materials;
        final double x, z;
        final Matrix4f transform = new Matrix4f();
        final float height, r, g, b;
        /** Whether it is the kit's Goku, the montages' caster; the montage playing on it, or null, and K's stage. */
        boolean kit;
        CgSequencePlayer move;
        Stage stage = Stage.IDLE;
        /** Its slots' kit materials by id, from its prefab, or empty; whether they are set on its instance yet. */
        List<String> kitMaterials = List.of();
        boolean dressed;
        /** Its custom depth stencil, which its outline reads it by; 0 for none. */
        int stencil;
        /** How far its prefab's root stands above its mesh's, in host units: 0 for a body with no prefab. */
        double rootLift;
        /** Its mesh's turn back to its actor's: the inverse of the prefab's Mesh node rotation (an ACharacter's yaw -90). */
        final Quaternionf meshToActor = new Quaternionf();
        int clip;
        int rate = 3;
        /** The viewer's clock, seconds: what R, {@code ,} and {@code .} move; its clip and face are read from it. */
        double time;
        /** When its clip started; the clip it fades from, when that started and when the fade began. */
        double clipStart, fadeFromStart, fadeAt;
        int fadeFrom = -1;
        boolean started;
        /** Its face's timeline: each stretch's start and clip, the face looping between blinks; null for no face. */
        @Nullable
        double[] faceAt;
        @Nullable
        CgAnimSequence[] faceClips;

        Actor(String name, int id, CgSkeletalMesh mesh, List<CgAnimSequence> clips, CgMaterial plain, double x, double z,
              float height, int rgb) {
            this.name = name;
            this.id = id;
            this.type = "harness:" + name.toLowerCase(Locale.ROOT);
            this.mesh = mesh;
            this.clips = new CopyOnWriteArrayList<>(clips);   // the demo's clips join after the screen
            this.plain = plain;
            this.x = x;
            this.z = z;
            CgAABB box = mesh.mesh().bounds(new CgAABB());
            // 0: as authored, the caster whose effects are sized for him (Kakarot's mesh component carries no scale)
            if (height <= 0f) height = (float) (box.maxY() - box.minY());
            float scale = height / (float) Math.max(box.maxY() - box.minY(), 1e-4);
            transform.scaling(scale).translate((float) -(box.minX() + box.maxX()) / 2f, (float) -box.minY(),
                    (float) -(box.minZ() + box.maxZ()) / 2f);
            this.height = height;
            this.r = (rgb >> 16 & 0xFF) / 255f;
            this.g = (rgb >> 8 & 0xFF) / 255f;
            this.b = (rgb & 0xFF) / 255f;
        }

        /** Its entity entered: its mesh rides the root, fitted to the floor, in its plain view until it is dressed. */
        @Override
        protected void onSpawn(CgEntity entity) {
            body = add(scene().skeletal(mesh).transform(transform).materials(s -> plain).customData(0, r, g, b, 1f));
            instance = body.anim();
            materials = new CgMaterialParameters(body);
        }

        /**
         * Its graph: the viewer's clip under the move's slot and, with a face, the face over facialbase under the move's
         * face slot; fed each frame from its clock.
         */
        void drive() {
            CgSlotNode viewer = CgSlotNode.of(VIEWER_SLOT, CgRefPoseNode.create());
            CgAnimGraph.Builder graph = CgAnimGraph.builder("harness:skinned-play/" + name.toLowerCase(Locale.ROOT), mesh.skeleton());
            if (faceAt != null) {
                graph.save("body", CgSlotNode.of(CgAnimGraph.DEFAULT_SLOT, viewer))
                        .output(CgLayeredBlendNode.of(CgCachedPoseNode.use("body")).layer(
                                CgSlotNode.of(FACE_SLOT, CgSlotNode.of(VIEWER_FACE_SLOT, CgCachedPoseNode.use("body"))),
                                CgBlendMask.branch(FACE_BRANCH, 1)));
            } else {
                graph.output(CgSlotNode.of(CgAnimGraph.DEFAULT_SLOT, viewer));
            }
            instance.graph(graph.build()).onUpdate((a, dt) -> feed(dt));
        }

        /** This frame's viewer entries, {@code dt} on: its clip, the one it fades from, and its face's stretch. */
        private void feed(float dt) {
            time += dt;
            CgAnimSlot viewer = instance.slot(VIEWER_SLOT);
            float in = fadeFrom < 0 ? 1f : (float) Math.min(1.0, (time - fadeAt) / FADE);
            if (in < 1f) viewer.play(clips.get(fadeFrom), loopTime(clips.get(fadeFrom), time - fadeFromStart), 1f - in);
            viewer.play(clips.get(clip), clipTime(), in);
            if (faceAt != null) {
                int at = Arrays.binarySearch(faceAt, time);
                int i = Math.max(0, at >= 0 ? at : -at - 2);
                instance.slot(VIEWER_FACE_SLOT).play(faceClips[i], loopTime(faceClips[i], time - faceAt[i]), 1f);
            }
        }

        float clipTime() {
            return loopTime(clips.get(clip), time - clipStart);
        }

        /** Plays clip {@code index} from its start, cross-fading from whatever played. */
        void play(int index) {
            if (started) {
                fadeFrom = clip;
                fadeFromStart = clipStart;
                fadeAt = time;
            }
            started = true;
            clip = Math.floorMod(index, clips.size());
            clipStart = time;
        }

        /** R: its clock back to 0, its clip from its start with no fade. */
        void restart() {
            time = 0;
            clipStart = 0;
            fadeFrom = -1;
        }

        /** Ends the montage playing: its clips leave the slot and its systems despawn at the sequencer's next evaluation. */
        void release() {
            if (move != null) move.stop();
            move = null;
            stage = Stage.IDLE;
        }

        /** Two lines: what it plays, then its clock; {@code indent} begins the second. */
        String line(String indent) {
            String state = instance.playing() ? "playing" : "paused";
            if (move != null) {
                String id = move.definition().id();
                return String.format(Locale.ROOT, "%s  %s %s%n%s%.2f s  %s  %.2fx", name, stage.name().toLowerCase(Locale.ROOT),
                        id.substring(id.lastIndexOf('/') + 1), indent, move.seconds(), state, RATES[rate]);
            }
            CgAnimSequence s = clips.get(clip);
            return String.format(Locale.ROOT, "%s  clip %d / %d  %s%n%s%.2f / %.2f s  %s  %.2fx", name, clip + 1,
                    clips.size(), s.name(), indent, clipTime(), s.duration(), state, RATES[rate]);
        }

        @Override
        public CgAnimInstance instance() {
            return instance;
        }

        @Override
        public CgAnimSequence clip(String id) {
            String last = id.substring(id.lastIndexOf('/') + 1);
            for (CgAnimSequence c : clips) if (c.name().contains(last)) return c;
            return null;
        }

        @Override
        public CgAttachment attachment(String socket) {
            if (socket != null) return body.attachment(socket);   // an unknown name answers where it stands
            // No socket: the actor's origin, its prefab's root, rootLift above the mesh's (an ACharacter's capsule centre),
            // turned as the actor rather than its mesh
            CgAttachment root = body.attachment("");
            return (point, turn) -> {
                if (!root.place(point, turn)) return false;
                point[1] += rootLift;
                if (turn != null) turn.mul(meshToActor);
                return true;
            };
        }

        /** Its prefab's {@code Mesh} node: the skinned mesh's own origin and turn, below the capsule's centre. */
        @Override
        @Nullable
        public CgAttachment node(String name) {
            return name.equals("Mesh") ? body.attachment("") : null;
        }

        /** A material parameter by name, on every slot of its mesh declaring it. */
        @Override
        public int slot(String name) {
            return materials == null ? -1 : materials.slot(name);
        }

        @Override
        public void set(int slot, float[] values, int mask) {
            materials.set(slot, values, mask);
        }

        @Override
        public void get(int slot, float[] out) {
            materials.get(slot, out);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** K's stages: the charge held, the shot's loop held, the shot's end playing out. */
    private enum Stage { IDLE, CHARGING, FIRING, ENDING }

    private final List<Actor> actors = new ArrayList<>();
    /** The scene's fake level's entities, and each fighter type's actor registration. */
    private final Fighters fighters = new Fighters();
    private final List<CgEntityActors.Registration> registrations = new ArrayList<>();
    /** The charge, shot and cut montages, the arena and the darkening, of the plan kit; null without it. */
    private CgKitAssets kit;
    /** Goku's body as the demo loads a kit character: his spec, and its materials, outline and pipelines. */
    @Nullable
    private CgKitActor.Spec gokuSpec;
    @Nullable
    private CgKitAssets bodyKit;
    private List<String> bodyMaterials = List.of();
    private boolean bodyOutlined;
    @Nullable
    private CgPipelinePrecache.Request bodyPipelines;
    /** The scene shown now, across a re-entry that keeps the client world's sequencer and camera system. */
    @Nullable
    private static CgSkinnedPlayScene current;
    @Nullable
    private CgCameraSystem cameras;
    private HarnessContext ctx;
    /** V: watch as a viewer the cut does not involve, its camera and its post not taken. */
    private boolean bystander;
    private final Matrix4f view = new Matrix4f(), projection = new Matrix4f();
    private final Matrix3f basis = new Matrix3f();
    private final Vector3f forward = new Vector3f(), right = new Vector3f(), up = new Vector3f(), eye = new Vector3f();
    private CgSequencer sequencer;
    /** The moves' projectile beams: Kakarot's ATProjectileBeam, standing in for RPG-Core's. */
    private KakarotProjectileBeam beams;
    private int selected;
    private CgMaterial material;
    private CgTickFunction submit;
    /** The engine's outline in the kit's look, once Goku is dressed: its volume, and its material for the tests. */
    @Nullable
    private CgPostVolume outline;
    @Nullable
    private CgMaterialInstance outlineMaterial;

    /** Under {@code -Dcrystalgraphics.harness.skinnedPlay.cut=true}: frames since Goku's cut was played unattended, or -1. */
    private int cutFrames = Boolean.getBoolean("crystalgraphics.harness.skinnedPlay.cut") ? 0 : -1, cutRuns, cutStart;
    /** OL5's gate, under {@code -Dcrystalgraphics.harness.skinnedPlay.outlineCheck=true} ({@link SkinnedOutlineCheck}). */
    private SkinnedOutlineCheck outlineCheck;
    /** Which of the outline's edge tests O shows: all, then depth, normal and ID alone. */
    private int outlineTests;
    private static final String[] OUTLINE_TESTS = {"all tests", "depth alone", "normal alone", "ID alone"};

    private boolean kitFailureLogged;
    /** E: Goku in his kit's look (its tone, bloom and stage colour), or in the frame's. */
    private boolean kitLook = true;
    @Nullable
    private CgPostSettings gokuGrade;
    /** Where the darkening's material sits in the plan kit's list. */
    private int darkenMaterial = -1;
    /** Whether the bodies' files have been read and their actors made, or their reading failed. */
    private boolean bodiesLoaded;
    /**
     * Behind the loading screen: the bodies read and Goku's materials and pipelines built, then the kit loaded.
     */
    private final CgLoadingProcess arena = new CgLoadingProcess() {
        @Override
        public String loading() {
            // The beam's cues once the kit's scan registered them: asked before, they fail as unregistered
            if (!beamsRequested && kit != null && kit.declared() && beams != null) {
                beamsRequested = true;
                beams.precache(BEAM).precache(BEAM_CUT);
            }
            if (!bodiesLoaded) return "loading Goku and Kurama";
            if (!bodyReady()) return "loading Goku's materials";
            if (kit == null || kit.failed()) return null;
            if (!kit.ready()) return "loading the kit";
            return null;
        }

        /** While the bodies load, their files read; after, the kit's own task measures it. */
        @Override
        public float progress() {
            CgLoadTask t = bodiesTask.get();
            return !bodiesLoaded && t != null ? t.reported() : Float.NaN;
        }
    };
    /** The bodies' read as the loading screen's task: set once its job has started. */
    private final AtomicReference<CgLoadTask> bodiesTask = new AtomicReference<>();
    /**
     * The battle capture's directional light (the ocean arena's) (5440): what Kakarot's cel shading is lit by outside a
     * move's own light, which wins at priority 1. Unreal's (6.797, 5.941, 4.574) travelling along -(0.5567, -0.3214,
     * 0.766), in the host's axes; at 6.8 it outshines the host's sun at the same priority.
     */
    @Nullable
    private CgDirectionalLights.Light stageLight;
    /** The skill's darkening, once the kit is ready; null where the action has none. */
    @Nullable
    private KakarotSkillDarken darken;
    private boolean darkenTried;
    @Nullable
    private Path skillAction;

    @Override
    public void init(HarnessContext ctx) {
        services = ctx.getRuntimeServices();
        material = CgMaterial.load("assets/harness/shader/skinned_view.shader");
        String root = System.getProperty("user.dir").replace('\\', '/');
        root = root.endsWith("gl-debug-harness") ? root.substring(0, root.length() - "gl-debug-harness".length()) : root + "/";
        Path gokuFolder = CgAssetMounts.folder(GOKU_KIT);
        gokuSpec = gokuFolder == null ? null : CgKitActorFile.readActor(gokuFolder);
        if (gokuSpec == null) LOGGER.warn("[skinned-play] the {} kit is not mounted: no Goku", GOKU_KIT);
        // The show's own clips (Kamehameha), beside his kit's
        String showClips = System.getProperty("crystalgraphics.harness.skinned.goku.clips", root + KIT + "ANM/cpl/C001A/BTL/SKL");
        String kurama = System.getProperty("crystalgraphics.harness.skinned.kurama", "X:/research/nsuns4/assets/5nrtspl1_extra/puppets/5nrvbod2.glb");

        // Every file read on the workers while the loading screen draws: the bodies, and the kit's plan, whose delivery
        // starts the kit's own load; the actors are made here once both have landed
        String kitRoot = root + KIT_ROOT, face = root + KIT + "ANM/cpl/C001A/FCE/";
        Path kitFolder = Paths.get(kitRoot);
        CgKitActor.Spec spec = gokuSpec;
        CgReply<Bodies> bodies = CgJob.run(() -> readBodies(spec, showClips, kurama, face, bodiesTask))
                .named("skinned-play bodies");
        CgReply<KitPlan> plan = spec != null
                ? CgJob.run(() -> readKitPlan(spec)).named("skinned-play kit").then(p -> loadBodyKit(spec, p))
                : CgReply.of(null);
        if (Files.isDirectory(kitFolder)) loadKit(kitFolder);
        bodiesTask.set(CgLoadPlan.get().track("skinned-play:bodies", bodies));
        CgLoadPlan.get().track("skinned-play:kitPlan", plan);
        CgReply.both(bodies, plan).then(loaded -> {
            try {
                addActors(loaded.first(), loaded.second());
            } finally {
                bodiesLoaded = true;
            }
        }).onError(e -> {
            LOGGER.warn("[skinned-play] reading the bodies failed: {}", e.detail(), e.cause());
            bodiesLoaded = true;
        });
        CgLoadingScreen.add(arena);
        CgPlatform.provide(CgLevels.HOST, CgLevels.single(CgWorldQuery.NONE, fighters));
        CgWorld client = CgWorld.client();
        // The cut's sound tracks play through it, each on its tick.
        if (client.subsystem(CgAudioEngine.class) == null) client.add(new CgAudioEngine());
        current = this;
        cameras = client.subsystem(CgCameraSystem.class);
        if (cameras == null) cameras = client.add(new CgCameraSystem());
        cameras.host(pose -> {
            if (current != null) current.hostPose(pose);
        });
        this.ctx = ctx;
        if (System.getProperty("crystalgraphics.harness.skinnedPlay.cutCapturePost", "true").equals("false")) {
            CgView.main().showFlags().post(false);
        }
        CgCueManager cues = CgCueManager.client();   // the engine's, wired as the client started
        // The engine's sequencer, as Minecraft's; its cameras answer the scene shown now's camera sequences
        sequencer = CgVfxSequencer.install(client, VFX.system(), cameras, id -> current == null ? null : current.cameraSequence(id));
        beams = installCut(sequencer, cues, player -> {
            for (Actor a : actors) if (a.move == player) return a;
            return null;
        });
        cameras.involved(owner -> current == null || !current.bystander);
        submit = client.schedule().add(CgTickGroup.SUBMIT, "harness:skinned-play", this::submit);
        stageLight = CgDirectionalLights.get().add(0).colour(1f, 5.941f / 6.797f, 4.574f / 6.797f, 6.797f)
                .travel(-0.5567f, -0.766f, 0.3214f);
        ctx.getCamera3D().moveCamera(2f, 3f, 6f);
        ctx.getCamera3D().setPitch(-10f);
    }

    /**
     * Goku's AnimBP face (AB_C000), from the FCE clips under {@code fce}: his face montage on FacialSlot over facialbase
     * (depth 1), its blink played in its place every {@link #blinkInterval} seconds with the face replayed after, as
     * OnMontageEnded does. A move's FacialSlot section plays over the face. No lip-sync layer: fbLowerFace's weight is
     * 0 in battle, where no voice has lip data.
     */
    private static void dressFace(Actor actor, Body body) {
        CgAnimSequence faceClip = body.face();
        if (faceClip == null) return;
        List<Double> at = new ArrayList<>();
        List<CgAnimSequence> clips = new ArrayList<>();
        at.add(0.0);
        clips.add(faceClip);
        CgAnimSequence blinkClip = body.blink();
        if (blinkClip != null) {
            // Laid out from a fixed seed rather than switched per frame, so a seek replays it exactly.
            // The timer restarts as a blink starts, so blinks are an interval apart start to start.
            double length = blinkClip.duration();
            Random rng = new Random(BLINK_SEED);
            for (double t = blinkInterval(rng); t + length <= BLINKS_FOR; t += Math.max(length, blinkInterval(rng))) {
                at.add(t);
                clips.add(blinkClip);
                at.add(t + length);
                clips.add(faceClip);
            }
        }
        actor.faceAt = at.stream().mapToDouble(Double::doubleValue).toArray();
        actor.faceClips = clips.toArray(new CgAnimSequence[0]);
        LOGGER.info("[skinned-play] Goku's face: {} on {}{}", faceClip.name(), FACE_SLOT, blinkClip != null ? ", blinking" : "");
    }

    /** {@code seconds} into {@code clip}, looping. */
    private static float loopTime(CgAnimSequence clip, double seconds) {
        double length = clip.duration();
        if (length <= 0) return 0f;
        double t = seconds % length;
        return (float) (t < 0 ? t + length : t);
    }

    /** A skinned body read from its files, and its face's clips; null clips where it has none. */
    private record Body(CgSkeletalMesh mesh, List<CgAnimSequence> clips, @Nullable CgAnimSequence face,
                        @Nullable CgAnimSequence blink, List<String> laterClips) {
    }

    /** Goku and Kurama, each null where its file is missing or plays nothing. */
    private record Bodies(@Nullable Body goku, @Nullable Body kurama) {
    }

    /** Reads {@code ids}' clips on workers after the screen drops and adds them to {@code actor}'s browser, in order. */
    private static void readLater(Actor actor, List<String> ids) {
        if (ids.isEmpty()) return;
        CgJob.run(() -> {
            List<List<CgAnimSequence>> read = new ArrayList<>();
            for (int i = 0; i < ids.size(); i++) read.add(null);
            CgJob.forEach(ids.size(), i -> read.set(i, CgMeshLoader.sequences(ids.get(i))));
            return read;
        }).named("skinned-play clips").then(read -> {
            for (List<CgAnimSequence> sequences : read) {
                for (CgAnimSequence clip : sequences) if (clip.trackCount() > 1) actor.clips.add(clip);
            }
            LOGGER.info("[skinned-play] {}: {} clips after the rest were read", actor.name, actor.clips.size());
        }).onError(e -> LOGGER.warn("[skinned-play] the demo's clips failed to read: {}", e.detail(), e.cause()));
    }

    /** Where {@code name} is in {@code clips}; 0 where it is not. */
    private static int indexOfClip(List<CgAnimSequence> clips, String name) {
        for (int i = 0; i < clips.size(); i++) if (clips.get(i).name().equals(name)) return i;
        return 0;
    }

    /**
     * Goku's kit blocks: his prefab's materials, one a slot, and its Mesh node (the root's lift above it, its turn
     * undone); his cast entry's outline.
     */
    private record KitPlan(List<String> materials, double rootLift, Quaternionf meshToActor, int stencil) {
    }

    /**
     * Every body file read in one split across the cores, each its own item: Goku's mesh and sockets from his kit's
     * spec, each of his clip files (the spec's folders, then the show's), his face's two clips, Kurama. A worker's.
     */
    private static Bodies readBodies(@Nullable CgKitActor.Spec goku, String showClips, String kurama, String fce,
                                     AtomicReference<CgLoadTask> task) {
        String faceName = System.getProperty("crystalgraphics.harness.skinned.goku.face", "C001A_FCE_Battle");
        File face = new File(fce + faceName + ".glb"), blink = new File(fce + faceName + "_blink.glb");
        boolean hasGoku = goku != null, hasKurama = new File(kurama).isFile();
        if (!hasKurama) LOGGER.warn("[skinned-play] no Kurama at {}", kurama);
        // The demo's clips beyond his idle load after the screen: read at once only the idle and the show's own
        List<String> files = new ArrayList<>(), later = new ArrayList<>();
        if (hasGoku) {
            for (String id : CgKitModels.clipFiles(goku)) (id.endsWith("/" + GOKU_IDLE + ".glb") ? files : later).add(id);
        }
        File[] show = hasGoku ? new File(showClips).listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".glb")) : null;
        if (show != null) {
            Arrays.sort(show);
            for (File f : show) files.add(f.getAbsolutePath());
        }
        // 0 Goku, 1 Kurama, 2 the face, 3 the blink, then the clip files, kept in their order
        Object[] read = new Object[4 + files.size()];
        AtomicInteger done = new AtomicInteger();
        CgJob.forEach(read.length, i -> {
            switch (i) {
                case 0 -> read[i] = hasGoku ? CgKitModels.withSockets(CgMeshLoader.skeletal(goku.namespace() + ":" + goku.mesh()), goku.kit(), goku.skeleton()) : null;
                case 1 -> read[i] = hasKurama ? CgMeshLoader.skeletal(kurama) : null;
                case 2 -> read[i] = hasGoku && face.isFile() ? CgMeshLoader.sequences(face.getPath()).get(0) : null;
                case 3 -> read[i] = hasGoku && blink.isFile() ? CgMeshLoader.sequences(blink.getPath()).get(0) : null;
                default -> read[i] = CgMeshLoader.sequences(files.get(i - 4));
            }
            CgLoadTask t = task.get();   // the loading screen's record: files read of all of them
            if (t != null) t.progress(done.incrementAndGet() / (float) read.length);
        });
        Body gokuBody = null, kuramaBody = null;
        if (read[0] instanceof CgSkeletalMesh mesh) {
            List<CgAnimSequence> clips = new ArrayList<>(mesh.sequences());
            for (int i = 4; i < read.length; i++) {
                @SuppressWarnings("unchecked")
                List<CgAnimSequence> sequences = (List<CgAnimSequence>) read[i];
                for (CgAnimSequence clip : sequences) {
                    if (clip.trackCount() > 1) clips.add(clip);   // the _dmy files move one locator
                }
            }
            CgAnimSequence faceClip = (CgAnimSequence) read[2];
            if (faceClip == null || mesh.skeleton().indexOfIgnoringCase(FACE_BRANCH) < 0) {
                LOGGER.warn("[skinned-play] Goku's face clip {} is missing: his face is the body's", face);
                faceClip = null;
            }
            if (!clips.isEmpty()) gokuBody = new Body(mesh, clips, faceClip, faceClip == null ? null : (CgAnimSequence) read[3], later);
        }
        if (read[1] instanceof CgSkeletalMesh mesh && !mesh.sequences().isEmpty()) {
            kuramaBody = new Body(mesh, new ArrayList<>(mesh.sequences()), null, null, List.of());
        }
        return new Bodies(gokuBody, kuramaBody);
    }

    /** Goku's kit blocks, from his spec's prefab and outline. A worker's. */
    private static KitPlan readKitPlan(CgKitActor.Spec spec) {
        Path prefab = spec.kit().resolve(spec.prefab());
        Quaternionf meshToActor = new Quaternionf();
        double rootLift = prefabMesh(prefab, spec.kit().resolve("units.yaml"), meshToActor);
        return new KitPlan(CgKitModels.prefabMaterials(prefab), rootLift, meshToActor, spec.outline() != null ? spec.stencil() : 0);
    }

    /**
     * Starts the load of Goku's materials and his outline's post (last: {@code bodyKit.material(slots)}), as the
     * animation demo loads a kit character.
     */
    private void loadBodyKit(CgKitActor.Spec spec, KitPlan plan) {
        List<String> materials = new ArrayList<>(plan.materials());
        bodyMaterials = plan.materials();
        bodyOutlined = spec.outline() != null;
        if (bodyOutlined) materials.add(spec.outline());
        materials.addAll(spec.post());   // after the outline: his stage's colour, drawn on him alone
        bodyKit = CgKitAssets.load(VFX.system(), spec.namespace(), spec.kit(), List.of(), materials, List.of(), List.of(), spec.shading());
    }

    /** The plan kit's load: the darkening's material, the montages. */
    private void loadKit(Path kitFolder) {
        darkenMaterial = 0;
        skillAction = kitFolder.resolve(SKILL_ACTION);
        kit = CgKitAssets.load(VFX.system(), KIT_NAMESPACE, kitFolder, List.of(), List.of(SKILL_DARKEN), List.of(CHARGE, SHOT, CUT, CUT_CAMERA), List.of(), SHADING);
    }

    /** His spec's post materials, loaded after his slots' and his outline's. */
    private List<CgMaterialDefinition> bodyPost() {
        int at = bodyMaterials.size() + (bodyOutlined ? 1 : 0);
        List<CgMaterialDefinition> out = new ArrayList<>();
        for (int i = 0; i < gokuSpec.post().size(); i++) out.add(bodyKit.material(at + i).get());
        return out;
    }

    /**
     * Whether Goku's kit materials, outline and their pipelines are ready (true without a Goku, or where his kit
     * failed): he is dressed then, never seen plain. Render thread.
     */
    private boolean bodyReady() {
        if (bodyKit == null || bodyKit.failed()) return true;
        if (!bodyKit.declared()) return false;
        int slots = bodyMaterials.size(), outlined = bodyOutlined ? 1 : 0, all = slots + outlined + gokuSpec.post().size();
        for (int i = 0; i < all; i++) if (!bodyKit.material(i).ready()) return false;
        if (bodyPipelines == null) {
            // What the skeletal component and the outline ask for at the spawn, built now: else the first draw is held
            bodyPipelines = CgPipelinePrecache.request(p -> {
                for (int i = 0; i < slots; i++) p.add(CgMaterial.of(bodyKit.material(i).get()), false, true);
                for (int i = slots; i < all; i++) p.addPass(CgMaterial.of(bodyKit.material(i).get()));
            });
        }
        return bodyPipelines.ready();
    }

    /**
     * The fighters as entities of the scene's fake level ({@link Fighters}), each drawn by its actor: registered by its
     * type, then entered as a host enters an entity joining its level. They play their first clips, Goku in his kit's
     * materials where it names one a slot.
     */
    private void addActors(Bodies bodies, @Nullable KitPlan plan) {
        Body goku = bodies.goku();
        if (goku != null) {
            Actor actor = new Actor("Goku", 1, goku.mesh(), goku.clips(), material, -2.0, -6.0, 0f, 0xFFF0A040);
            actor.kit = true;
            readLater(actor, goku.laterClips());
            if (plan != null) {
                int slots = goku.mesh().mesh().submeshCount();
                if (plan.materials().size() == slots) {
                    actor.kitMaterials = plan.materials();
                    actor.stencil = plan.stencil();
                } else if (!plan.materials().isEmpty()) {
                    LOGGER.warn("[skinned-play] Goku's prefab names {} materials for {} slots: drawn plain", plan.materials().size(), slots);
                }

                actor.rootLift = plan.rootLift();
                actor.meshToActor.set(plan.meshToActor());
            }
            actors.add(actor);
        }
        Body kurama = bodies.kurama();
        if (kurama != null) actors.add(new Actor("Kurama", 2, kurama.mesh(), kurama.clips(), material, 8.0, -16.0, 9f, 0xFFE06030));
        fighters.set(actors);
        for (Actor actor : actors) {
            registrations.add(CgEntityActors.register(actor.type, () -> actor));
            CgNetEntities.entered(actor.id, actor.type);
        }
        if (goku != null) dressFace(actors.get(0), goku);
        for (Actor actor : actors) {
            actor.drive();
            actor.play(actor.kit ? indexOfClip(actor.clips, GOKU_IDLE) : 0);
            if (!Double.isNaN(PAUSED_AT)) {
                actor.instance.playing(false);
                actor.time = PAUSED_AT;
            }
            LOGGER.info("[skinned-play] {}: {} bones, {} clips{}", actor.name, actor.mesh.skeleton().boneCount(),
                    actor.clips.size(), actor.kit ? ", K charges the kit's Kamehameha" : "");
        }
    }

    /**
     * The scene's level: its fighters as entities standing still where their actors are placed, facing +z (body yaw
     * 180, so an actor's root stands unturned). Nothing else asks for them: no box, nothing in a region, so effects and
     * collisions see no entity, as the harness's own level had none.
     */
    private static final class Fighters implements CgEntityQuery {
        private volatile List<Actor> all = List.of();

        void set(List<Actor> actors) {
            all = List.copyOf(actors);
        }

        @Nullable
        private Actor of(int id) {
            for (Actor a : all) if (a.id == id) return a;
            return null;
        }

        @Override public int localPlayer() { return -1; }
        @Override public int cameraEntity() { return -1; }

        @Override
        public boolean pose(int id, float partialTick, double[] out) {
            Actor a = of(id);
            if (a == null) return false;
            Arrays.fill(out, 0, POSE_LENGTH, 0.0);
            out[X] = a.x;
            out[Z] = a.z;
            out[HEIGHT] = a.height;
            out[EYE_HEIGHT] = a.height * 0.9;
            // Yaw 0 faces +z, the meshes' own front: the root stays unturned
            out[YAW] = out[BODY_YAW] = out[HEAD_YAW] = 0.0;
            return true;
        }

        @Override public int flags(int id) { return of(id) == null ? 0 : ALIVE | LIVING | ON_GROUND; }
        @Override public int kind(int id) { return KIND_OTHER; }
        @Override public boolean box(int id, float partialTick, CgBoxSink out) { return false; }
        @Override public int parent(int id) { return of(id) == null ? -1 : id; }
        @Override public int rootVehicle(int id) { return of(id) == null ? -1 : id; }
        @Override public void within(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, IntConsumer visitor) { }
    }

    /** Kakarot's next blink, in seconds: 15 times the mean of 20 uniform draws, 7.5 s on average (its facial tick). */
    private static double blinkInterval(Random rng) {
        double sum = 0;
        for (int i = 0; i < 20; i++) sum += rng.nextDouble();
        return 15.0 * sum / 20;
    }

    /**
     * The node drawing a prefab's mesh: how far the root stands above it, minus its height (Goku's Mesh at z -100 cm
     * under the Blueprint's capsule), answered, and its turn undone into {@code meshToActor}. 0 and unturned where the
     * prefab or its mesh node has no location.
     */
    private static double prefabMesh(Path prefab, Path units, Quaternionf meshToActor) {
        if (!Files.isRegularFile(prefab) || !Files.isRegularFile(units)) return 0.0;
        try {
            CgUnits kitUnits = CgUnits.of(((Map<?, ?>) CgAssetYaml.read(Files.readString(units))).get("units"), CgUnits.HOST);
            Map<?, ?> tree = (Map<?, ?>) CgAssetYaml.read(Files.readString(prefab));
            for (Object node : (List<?>) tree.get("nodes")) {
                Map<?, ?> n = (Map<?, ?>) node;
                if (!(n.get("meshes") instanceof List<?> || n.get("skeletal") instanceof Map<?, ?>) || !(n.get("location") instanceof List<?> at)) continue;
                List<?> host = (List<?>) kitUnits.toHost(at, CgQuantity.POSITION);
                kitUnits.rotationToHost(n.get("rotation"), meshToActor).invert();
                return -((Number) host.get(1)).doubleValue();
            }
            return 0.0;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** In SUBMIT: the moves' ends, the kit's dressing and the darkening. The client scene draws the actors. */
    private void submit(float dt) {
        for (Actor actor : actors) {
            if (actor.stage == Stage.ENDING && actor.move.finished()) {
                actor.release();
                LOGGER.info("[skinned-play] {}: the shot played out", actor.name);
                if (actor.kit && cutsPlayed > 0) {
                    services.profileEnd();
                    if (cutsPlayed < CUTS) {
                        rearm = true;
                    } else if (!Double.isNaN(STEADY)) {
                        // Counted in frames: writing the cut's profile stalls for seconds, which the clock would skip.
                        steadyAfterIn = STEADY_SETTLE_FRAMES;
                    } else if (!Double.isNaN(EXIT_AFTER)) {
                        exitAt = elapsed + EXIT_AFTER;
                    }
                } else if (!Double.isNaN(EXIT_AFTER) && actor.kit) {
                    exitAt = elapsed + EXIT_AFTER;
                }
            }
            if (kit != null && kit.failed() && !kitFailureLogged) {
                kitFailureLogged = true;
                LOGGER.warn("[skinned-play] the kit failed to load: {}", kit.failures());
            }
            if (bodyKit != null && !actor.dressed && !actor.kitMaterials.isEmpty() && bodyReady()) {
                {
                    dress(actor);
                    LOGGER.info("[skinned-play] {}: drawn in its {} kit materials, at frame {}", actor.name, actor.kitMaterials.size(), frameNumber);
                    if (outline == null && actor.stencil > 0) {
                        // The engine's outline in the kit's look: before every post material, as the game's outline
                        // draws after lighting (cut capture 4376), so the stage's colouring and a skill's grade darken it
                        outlineMaterial = CgOutline.material(CgMaterial.of(bodyKit.material(actor.kitMaterials.size()).get()));
                        outline = CgScene.client().postVolume(CgOutline.settings(outlineMaterial)).spawn();
                        if (Boolean.getBoolean("crystalgraphics.harness.skinnedPlay.outlineYellow")) {
                            // A debug view: every pixel the outline draws in full yellow, not the capture's 0.35 black
                            outlineMaterial.vec4("OutlineColor", 1f, 1f, 0f, 1f).set1f("Intensity", 1f)
                                    .set1f("UseOutlineColor", 1f);
                        }
                        LOGGER.info("[skinned-play] {}: outlined by {}", actor.name, BATTLE_OUTLINE);
                        if (Boolean.getBoolean("crystalgraphics.harness.skinnedPlay.outlineCheck")) {
                            outlineCheck = new SkinnedOutlineCheck(outline, outlineMaterial, List.of(actor.instance), actor.x, actor.z, actor.height,
                                    keyed -> sequencer.play(keyed, Map.of("caster", actor)));
                        }
                    }
                }
            }
            if (actor.kit && kit != null && kit.ready()) darken(dt, actor.move != null);
        }
    }

    /**
     * {@code actor} in its kit materials (each slot's own instance made as its clips' curves and its moves set a
     * parameter), and the stencil
     * the outline reads it by. The outline itself is the scene's, set by the real Goku alone.
     */
    private void dress(Actor actor) {
        actor.body.materials(s -> CgMaterial.of(bodyKit.material(s).get())).customData(0, 0f, 0f, 0f, 0f)
                .grade(kitLook ? (gokuGrade = CgVfxKitLook.grade(gokuSpec.namespace(), bodyPost())) : null);
        actor.dressed = true;
        if (actor.stencil > 0) actor.body.customDepth(actor.stencil);   // the mark's bits; 5-7 are its look's
    }


    /** The cut's own kind on {@code sequencer}, beside the engine's: the beam its notify fires through {@code cues}. */
    private KakarotProjectileBeam installCut(CgSequencer sequencer, CgCueManager cues, Function<CgSequencePlayer, CgSequenceRole> casters) {
        return KakarotProjectileBeam.install(sequencer, cues, casters);
    }

    /** Whether the beam's cues were asked for: once the kit is declared, by {@link #arena}. */
    private boolean beamsRequested;

    /** The harness camera as the camera system's host: its eye, its look and the projection's horizontal FOV. */
    private void hostPose(CgCameraPose out) {
        Camera3D cam = ctx.getCamera3D();
        cam.getViewMatrix();   // its look, current
        Vector3f look = cam.getLookVector();
        forward.set(look).normalize();
        right.set(forward).cross(0, 1, 0).normalize();
        up.set(right).cross(forward).normalize();
        // The pose's turn takes +x to its forward and +y to its up; +z is then their cross, its right.
        basis.set(forward.x, forward.y, forward.z, up.x, up.y, up.z, right.x, right.y, right.z);
        out.location(cam.getPosX(), cam.getPosY(), cam.getPosZ()).fov((float) Math.toDegrees(2 * Math.atan(1 / ctx.getProjection().m00())));
        out.rotation().setFromNormalized(basis);
    }

    @Nullable
    private CgSequenceDefinition cameraSequence(String id) {
        return kit != null && kit.declared() && id.equals(CUT_CAMERA) && kit.sequence(3).ready() ? kit.sequence(3).get() : null;
    }

    /** The camera system's pose while it controls the view, so the runner's floor is drawn from it too. */
    @Override
    public boolean worldView(HarnessContext ctx, Matrix4f outView, Matrix4f outProjection) {
        cut = cameras != null && cameras.controls();
        if (!cut) return false;
        // The camera system's pose: its eye, its turn's forward and up, its horizontal FOV over the projection's aspect.
        CgCameraPose pose = cameras.pose();
        pose.rotation().transform(forward.set(1, 0, 0));
        pose.rotation().transform(up.set(0, 1, 0));
        eye.set((float) pose.location().x, (float) pose.location().y, (float) pose.location().z);
        view.setLookAt(eye.x, eye.y, eye.z, eye.x + forward.x, eye.y + forward.y, eye.z + forward.z, up.x, up.y, up.z);
        Matrix4f base = ctx.getProjection();
        float m00 = (float) (1 / Math.tan(Math.toRadians(pose.fov()) / 2));
        projection.set(base).m00(m00).m11(m00 * base.m11() / base.m00());
        outView.set(view);
        outProjection.set(projection);
        return true;
    }

    /** Whether this frame draws from the camera system's pose, as {@link #worldView} found it. */
    private boolean cut;

    /** The frame being drawn: when the kit came ready, in the log. */
    private long frameNumber;
    /** Seconds after Goku's kit is ready to press X, and after the shot plays out to end the run; NaN for never. */
    private static final double CUT_AFTER = seconds("crystalgraphics.harness.skinnedPlay.cutAfter"),
            EXIT_AFTER = seconds("crystalgraphics.harness.skinnedPlay.exitAfter");
    /** How many scripted cuts: each after the last plays out by {@link #CUT_AFTER}; the run ends after the last. */
    private static final int CUTS = Integer.getInteger("crystalgraphics.harness.skinnedPlay.cuts", 1);
    /**
     * {@code -Dcrystalgraphics.harness.skinnedPlay.cutCaptureAt=<seconds>[,<seconds>...]}: a capture, {@code cut<seconds>},
     * as the first scripted cut's sequence reaches each time, ascending, to compare against a game capture of the same
     * beat. {@code .cutCapturePost=false} draws the main view without post, for the pre-post pair.
     */
    private static final double[] CUT_CAPTURE_AT = Arrays.stream(
            System.getProperty("crystalgraphics.harness.skinnedPlay.cutCaptureAt", "").split(","))
            .map(String::trim).filter(t -> !t.isEmpty()).mapToDouble(Double::parseDouble).sorted().toArray();
    private int cutCaptured;
    /**
     * {@code -Dcrystalgraphics.harness.skinnedPlay.pausedAt=<seconds>}: every actor made paused at that time of its first
     * clip, so captures of a shading change hold one pose from the first frame; NaN plays as ever.
     */
    private static final double PAUSED_AT = seconds("crystalgraphics.harness.skinnedPlay.pausedAt");
    /**
     * Seconds of steady play profiled either side of the cuts, as {@code steady-before} (ending at the first cut) and
     * {@code steady-after} (from a second after the last plays out, then the run ends); NaN for neither. Under
     * {@code profile.ring}; {@link #CUT_AFTER} must be longer.
     */
    private static final double STEADY = seconds("crystalgraphics.harness.skinnedPlay.steady");
    /** Frames after the last cut plays out before {@code steady-after} opens: past its profile's write and the GPU's clock. */
    private static final int STEADY_SETTLE_FRAMES = 240;
    private int steadyAfterIn = -1;
    private boolean steadyOpen;
    /** The scene's clock, and when the scripted cut and the run's end fall on it; negative until known. */
    private double elapsed, cutAt = -1, exitAt = -1;
    /** A cut played out: the next is timed from the frame after, past the stall of writing its profile. */
    private boolean rearm;
    private int cutsPlayed;
    private boolean running = true;
    private RuntimeServices services;

    private static double seconds(String property) {
        String value = System.getProperty(property);
        return value == null ? Double.NaN : Double.parseDouble(value);
    }

    /**
     * The scripted cuts: X, {@link #CUT_AFTER} seconds after the kit is ready and again that long after each plays out,
     * {@link #CUTS} of them, each profiled as {@code cut-<n>} under {@code profile.ring}; the run's end
     * {@link #EXIT_AFTER} after the last plays out.
     */
    private void script() {
        Actor goku = null;
        for (Actor a : actors) if (a.kit) goku = a;
        if (goku == null || Double.isNaN(CUT_AFTER)) return;
        // From the kit's readiness, not Goku's dressing: he dresses before its systems are rehearsed, and X is refused
        // until they are.
        if (cutAt < 0 && goku.dressed && kit.ready() || rearm) cutAt = elapsed + CUT_AFTER;
        rearm = false;
        if (!Double.isNaN(STEADY) && cutsPlayed == 0 && cutAt >= 0 && cutAt != Double.MAX_VALUE && !steadyOpen
                && elapsed >= cutAt - STEADY) {
            services.profileBegin("steady-before");
            steadyOpen = true;
        }
        if (cutAt >= 0 && elapsed >= cutAt && cutAt != Double.MAX_VALUE) {
            cutAt = Double.MAX_VALUE;
            cutsPlayed++;
            if (steadyOpen) {
                services.profileEnd();
                steadyOpen = false;
            }
            LOGGER.info("[skinned-play] the scripted cut {}, at frame {}", cutsPlayed, frameNumber);
            services.profileBegin("cut-" + cutsPlayed);
            cut(goku);
        }
        if (cutCaptured < CUT_CAPTURE_AT.length && cutsPlayed == 1 && goku.move != null
                && goku.move.seconds() >= CUT_CAPTURE_AT[cutCaptured]) {
            double at = CUT_CAPTURE_AT[cutCaptured++];
            LOGGER.info("[skinned-play] captured the cut at {} s ({} asked), frame {}", goku.move.seconds(), at, frameNumber);
            ctx.getArtifactService().requestCapture(String.format(Locale.ROOT, "cut%.3f", at));
        }
        if (steadyAfterIn > 0 && --steadyAfterIn == 0) {
            steadyAfterIn = -1;
            exitAt = elapsed + STEADY;
            // What outlives the cuts: the steady frame after them pays for it.
            LOGGER.info("[skinned-play] {} effects alive after the cuts", VFX.system().effects().size());
            for (CgVfxEffect<?> e : VFX.system().effects()) {
                LOGGER.info("[skinned-play] alive after the cuts: {} age {} state {}", e instanceof CgVfxSystemInstance<?> s
                        ? s.definition().name() : e.getClass().getSimpleName(), e.age(), e.state());
            }
            services.profileBegin("steady-after");
            steadyOpen = true;
        }
        if (exitAt >= 0 && elapsed >= exitAt) {
            if (steadyOpen) services.profileEnd();
            steadyOpen = false;
            running = false;
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        frameNumber = frame.getFrameNumber();
        elapsed = frame.getElapsedTime();
        script();
        if (cut) {
            HarnessWorld.fire(ctx, view, projection);
        } else {
            HarnessWorld.fire(ctx, ctx.getCamera3D().getViewMatrix(), ctx.getProjection());
        }
        if (outlineCheck != null) outlineCheck.frame(ctx);
        if (cutFrames >= 0 && kit != null && kit.ready()) cutCheck();
        subtitleWatch();
    }

    /** The subtitle last logged. */
    private String subtitle;

    /** Logs each line the subtitles show as it changes: what, who, in which look, and when in the cut. */
    private void subtitleWatch() {
        CgAudioEngine audio = CgWorld.client().subsystem(CgAudioEngine.class);
        String text = audio == null ? null : audio.subtitles().text();
        if (Objects.equals(text, subtitle)) return;
        subtitle = text;
        Actor goku = null;
        for (Actor a : actors) if (a.kit) goku = a;
        String at = goku == null || goku.move == null ? "" : String.format(Locale.ROOT, " at %.2f s", goku.move.seconds());
        System.out.println(text == null ? "[skinned-play] subtitle cleared" + at + "; " + audio.subtitleFramesDrawn() + " frames drawn"
                : "[skinned-play] subtitle \"" + text + "\" by " + audio.subtitles().speaker() + ", in "
                + (audio.subtitles().style() != null ? "its game's style" : "the canvas look") + at);
    }

    /** The cut played twice, unattended, 300 frames after the kit is ready: the move's light and plays logged each second. */
    private void cutCheck() {
        Actor goku = null;
        for (Actor a : actors) if (a.kit) goku = a;
        if (goku == null) return;
        int frame = cutFrames++;
        // Warmed first: the frame after a cold start spans the pipelines' builds, and the whole cut with it.
        if (frame == 300 || frame > 300 && cutRuns == 1 && goku.move == null) {
            cutRuns++;
            cut(goku);
            cutStart = frame;
        }
        if (frame < 300 || (frame - cutStart) % 60 != 1 && goku.move != null) return;
        CgDirectionalLights.Light light = CgDirectionalLights.get().active(1f);
        System.out.println("[skinned-play] cut " + cutRuns + " at " + (goku.move == null ? "its end" : String.format("%.2f s", goku.move.seconds()))
                + ": " + sequencer.players().size() + " plays; directional light " + (light == null ? "the sun"
                : "priority " + light.priority() + ", travelling (" + light.dx() + ", " + light.dy() + ", " + light.dz() + "), colour ("
                + light.red() + ", " + light.green() + ", " + light.blue() + ")"));
        if (goku.move == null && cutRuns == 2) {
            System.out.println("[skinned-play] cut done");
            cutFrames = -1;
        }
    }

    @Override
    public boolean consumeKeyboardEvent(CgSystemInput.Keyboard.Event event) {
        if (!event.pressed() || actors.isEmpty()) return true;
        Actor actor = actors.get(selected);
        CgAnimInstance instance = actor.instance;
        switch (event.key()) {
            case CgKeyCodes.KEY_TAB -> selected = (selected + 1) % actors.size();
            case CgKeyCodes.KEY_N -> actor.play(actor.clip + 1);
            case CgKeyCodes.KEY_B -> actor.play(actor.clip - 1);
            case CgKeyCodes.KEY_R -> actor.restart();
            case CgKeyCodes.KEY_P -> {
                instance.playing(!instance.playing());
                rate(actor, actor.rate);
            }
            case CgKeyCodes.KEY_COMMA -> step(actor, -FRAME);
            case CgKeyCodes.KEY_PERIOD -> step(actor, FRAME);
            case CgKeyCodes.KEY_U -> rate(actor, actor.rate - 1);
            case CgKeyCodes.KEY_I -> rate(actor, actor.rate + 1);
            case CgKeyCodes.KEY_K -> kamehameha(actor);
            case CgKeyCodes.KEY_X -> cut(actor);
            case CgKeyCodes.KEY_V -> bystander = !bystander;
            case CgKeyCodes.KEY_E -> kitLook(!kitLook);
            case CgKeyCodes.KEY_O -> {
                if (outline == null) break;
                outlineTests = (outlineTests + 1) % OUTLINE_TESTS.length;
                CgOutline.tests(outlineMaterial, outlineTests < 2, outlineTests == 0 || outlineTests == 2,
                        outlineTests == 0 || outlineTests == 3);
            }
            default -> {
            }
        }
        return true;
    }

    /**
     * , .: pauses the actor and steps it a frame. A move playing (K, X) is sought there, its systems drawn at that frame
     * with their seeds and its camera with it; otherwise its clip is.
     */
    private void step(Actor actor, float seconds) {
        actor.instance.playing(false);
        rate(actor, actor.rate);
        if (actor.move != null && !actor.move.stopped()) {
            actor.move.seek(Math.max(0, actor.move.seconds() + seconds));
        } else {
            actor.time = Math.max(0, actor.time + seconds);
        }
    }

    /**
     * U/I: the actor's rate, on its clips, its move and the move's particles; P holds all three at 0. A move poses the
     * body from its own clock, so the clips' rate alone leaves a cut at full speed; its systems run on the world's.
     */
    private void rate(Actor actor, int index) {
        actor.rate = Math.max(0, Math.min(RATES.length - 1, index));
        float r = RATES[actor.rate];
        float moving = actor.instance.playing() ? r : 0f;
        if (actor.move != null) actor.move.rate(moving);
        // a kit actor's rate is the world's dilation, which its clips already run under
        actor.instance.rate(actor.kit ? 1f : r);
        if (actor.kit) CgWorld.client().timeDilation(moving);
    }

    /** K: the charge, then the shot (its loop held), then the shot's end; the end plays out and lets go by itself. */
    private void kamehameha(Actor actor) {
        if (!actor.kit || kit == null || !kit.ready()) return;
        switch (actor.stage) {
            case IDLE -> {
                actor.move = sequencer.play(kit.sequence(0).get(), Map.of("caster", actor));
                actor.stage = Stage.CHARGING;
            }
            case CHARGING -> {
                actor.move.stop();
                actor.move = sequencer.play(kit.sequence(1).get(), Map.of("caster", actor));
                actor.stage = Stage.FIRING;
            }
            case FIRING -> {
                CgSequenceDefinition shot = actor.move.definition();
                actor.move.jumpTo(shot.seconds(shot.compositeSection(SHOT_END).from()));   // Montage_JumpToSection
                actor.stage = Stage.ENDING;
            }
            case ENDING -> actor.release();
        }
        rate(actor, actor.rate);
        LOGGER.info("[skinned-play] {}: {} ({})", actor.name, actor.stage, actor.move == null ? "let go" : actor.move.definition().id());
    }

    /** The skill's darkening, made at the kit's first ready frame, toward on while the actor's move plays. */
    private void darken(float dt, boolean running) {
        if (!darkenTried) {
            darkenTried = true;
            try {
                darken = KakarotSkillDarken.of(skillAction, kit.material(darkenMaterial).get());
            } catch (IOException e) {
                LOGGER.warn("[skinned-play] the skill's action file did not read: {}", e.toString());
            }
        }
        if (darken != null) darken.update(dt, running);
    }

    /** E: Goku in his kit's look, or in the frame's: the grade his kit's look.yaml and his stage colour give his pixels alone. */
    private void kitLook(boolean on) {
        kitLook = on;
        for (Actor actor : actors) if (actor.dressed) actor.body.grade(on ? gokuGrade : null);
        LOGGER.info("[skinned-play] the kit's look {}", on ? "on" : "off");
    }

    /**
     * X: the cut from the start, whatever was playing, which ends at once with its particles, so a repeated X starts
     * clean; the cut plays out and lets go by itself.
     */
    private void cut(Actor actor) {
        if (!actor.kit || kit == null || !kit.ready()) return;
        if (actor.move != null) actor.move.kill();
        actor.move = sequencer.play(kit.sequence(2).get(), Map.of("caster", actor));
        actor.stage = Stage.ENDING;
        rate(actor, actor.rate);
        LOGGER.info("[skinned-play] {}: the cut ({})", actor.name, actor.move.definition().id());
    }

    @Override
    public String hudLine() {
        if (actors.isEmpty()) return "skinned-play: no meshes found (see the scene's javadoc for the paths)";
        // Blocks a blank line apart, a few short lines each: who plays what, the clip's keys, the move, the stage
        StringBuilder sb = new StringBuilder("\nActor [Tab]\n");
        for (int i = 0; i < actors.size(); i++) {
            sb.append(i == selected ? "> " : "   ").append(actors.get(i).line("      ").replace("\r", "")).append('\n');
        }
        sb.append("\nClip [N/B]   Pause [P]   Frame [, .]\n");
        sb.append("Rate [U/I]   Restart [R]\n");
        sb.append("\nKamehameha [K]: Goku's charge, fire, end\n");
        sb.append("Cut [X]   View [V]: ").append(bystander ? "yours, a bystander" : "the cut's camera").append('\n');
        sb.append("\nKit look [E]: ").append(kitLook ? "on" : "off").append("   Night [F9]");
        if (outline != null) sb.append("\nOutline [O]: ").append(OUTLINE_TESTS[outlineTests]);
        if (kit != null && kit.failed()) sb.append("\n\nThe kit failed to load: ").append(kit.failures());
        else if (kit != null && !kit.ready()) sb.append("\n\nLoading the kit...");
        return sb.toString();
    }

    @Override
    public void dispose() {
        CgLoadingScreen.remove(arena);
        if (submit != null) submit.close();
        if (beams != null) beams.close();
        if (outline != null) outline.remove();
        if (darken != null) darken.close();
        if (stageLight != null) stageLight.close();
        CgWorld.client().timeDilation(1f);   // the client world outlives the scene
        for (Actor actor : actors) {
            actor.release();
            CgNetEntities.left(actor.id);
        }
        for (CgEntityActors.Registration r : registrations) r.close();
        CgPlatform.provide(CgLevels.HOST, null);
    }

    @Override public boolean isRunning()                { return running; }
    @Override public boolean uses3DCamera()             { return true; }
    @Override public boolean shouldShutdownOnComplete() { return !Double.isNaN(EXIT_AFTER); }
    @Override public boolean editorEnvironment()        { return true; }
}
