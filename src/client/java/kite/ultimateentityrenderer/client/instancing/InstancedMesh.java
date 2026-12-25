package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.6 {

import com.mojang.blaze3d.systems.RenderSystem;
//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
//? if >=26.2 {
import com.mojang.blaze3d.buffers.GpuBufferSlice;
//?}
*///?}
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * One uploaded mesh plus the CPU-side instance records of the current frame.
 *
 * <p>The vertex buffer is static. The instance records are staged off-heap while displays submit and
 * handed to the backend's transient memory at draw time, so there is no per-mesh GPU instance buffer
 * to grow, orphan or keep alive.
 */
public final class InstancedMesh {
	int layerOrder;
	// Centre of the vertex bounds (mesh space): where a sorted draw measures this mesh's distance from.
	float centreX, centreY, centreZ;
	/** Quads in one batch of lone texts; the shared index buffer is kept at least this big. See TextBatches. */
	static final int BATCH_QUADS = 8192;

	private GpuBuffer vertexBuffer;
	private int indexCount;
	/** The uploaded bytes (the pool's key holds them anyway), for TextBatches to move and gather. */
	ByteBuffer vertices;
	/** How many displays' instances this mesh stands for: 1, or a batch's members. */
	int members = 1;
	// A batch: this frame's vertices off-heap, and from 26.2 where they were uploaded.
	ByteBuffer batch;
	//? if >=26.2 {
	private GpuBufferSlice slice;
	//?}

	private ByteBuffer staging;

	private int instanceCount;
	private int instanceCapacity = 64;
	private boolean active;
	private boolean closed;

	private InstancedMesh(GpuBuffer vertexBuffer, int indexCount) {
		this.vertexBuffer = vertexBuffer;
		this.indexCount = indexCount;
		this.staging = MemoryUtil.memAlloc(instanceCapacity * DisplayVertexFormat.INSTANCE_STRIDE);
	}

	/** @param vertexData interleaved vertices in {@link DisplayVertexFormat#VERTEX} layout */
	public static InstancedMesh upload(ByteBuffer vertexData, int quadCount) {
		GpuBuffer buffer = RenderSystem.getDevice().createBuffer(
				() -> "Display instanced mesh", GpuBuffer.USAGE_VERTEX, vertexData);
		// The shared quad index buffer must already be big enough when the draw runs inside a pass.
		RenderCompat.ensureQuadIndices(Math.max(quadCount, BATCH_QUADS) * 6);
		return new InstancedMesh(buffer, quadCount * 6);
	}

	//? if >=1.21.6 {
	/** An empty batch; {@link #append} fills it. */
	static InstancedMesh batch() {
		return new InstancedMesh(null, 0);
	}

	void reset(int order) {
		layerOrder = order;
		indexCount = 0;
		instanceCount = 0;
		members = 0;
		TextBatches.identity(staging, nextInstance());
	}

	/** Makes room for {@code member}'s vertices; @return where they start. */
	int reserve(InstancedMesh member) {
		int at = indexCount / 6 * 4 * DisplayVertexFormat.VERTEX_STRIDE;
		batch = TextBatches.grow(batch, at + member.vertices.limit());
		batch.clear();
		indexCount += member.vertices.limit() / DisplayVertexFormat.VERTEX_STRIDE / 4 * 6;
		members++;
		return at;
	}

	ByteBuffer batchBytes() {
		return batch.position(0).limit(indexCount / 6 * 4 * DisplayVertexFormat.VERTEX_STRIDE);
	}

	//? if >=26.2 {
	void vertexSlice(GpuBufferSlice uploaded) {
		slice = uploaded;
	}

	GpuBufferSlice vertexSlice() {
		return slice != null ? slice : vertexBuffer.slice();
	}
	//?} else {
	/*// Outside any pass: the hooks of 26.1 call prepare() before opening theirs.
	void vertexData() {
		if (vertexBuffer != null) vertexBuffer.close();
		vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "Display text batch", GpuBuffer.USAGE_VERTEX, batchBytes());
	}
	*///?}
	//?}

	/** @return true the first time this frame, so a shared mesh joins the draw list exactly once. */
	public boolean markActive() {
		if (active) return false;
		active = true;
		return true;
	}

	public void beginFrame() {
		// A resource reload closes the pool without emptying last frame's draw list.
		if (closed) return;
		active = false;
		instanceCount = 0;
	}

	/**
	 * @return the byte offset of a fresh slot in {@link #staging()}; the caller writes exactly
	 * {@link DisplayVertexFormat#INSTANCE_STRIDE} bytes there. Call before {@link #staging()}: growing replaces the buffer.
	 */
	public int nextInstance() {
		if (instanceCount == instanceCapacity) {
			instanceCapacity *= 2;
			staging = MemoryUtil.memRealloc(staging, instanceCapacity * DisplayVertexFormat.INSTANCE_STRIDE);
			staging.clear();
		}
		// instanceBytes() narrowed the limit for last frame's upload; absolute puts check against it.
		if (instanceCount == 0) staging.clear();
		return instanceCount++ * DisplayVertexFormat.INSTANCE_STRIDE;
	}

	/** Native order, written with absolute puts. Not {@code MemoryUtil.memPut*}: on LWJGL builds backed by FFM each
	 * of those goes through a caller-sensitive {@code reinterpret}, and when the JIT does not inline it that cost
	 * 26.1.x 60 ms a frame for 8000 instances. */
	public ByteBuffer staging() {
		return staging;
	}

	public int instanceCount() {
		return instanceCount;
	}

	public int indexCount() {
		return indexCount;
	}

	public GpuBuffer vertexBuffer() {
		return vertexBuffer;
	}

	/** This frame's records, positioned for upload. Valid until the next {@link #nextInstance()}. */
	public ByteBuffer instanceBytes() {
		// The staging buffer itself, windowed to what was written: no view object per mesh per frame.
		return staging.position(0).limit(instanceCount * DisplayVertexFormat.INSTANCE_STRIDE);
	}

	public void close() {
		if (closed) return;
		closed = true;
		if (vertexBuffer != null) vertexBuffer.close();
		if (batch != null) MemoryUtil.memFree(batch);
		MemoryUtil.memFree(staging);
	}
}
//?} else if >=1.21 {
/*import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

// 1.21.5: one uploaded mesh as a VAO of its own (static vertex buffer, the shared quad indices, and an
// instance buffer rewritten every frame), drawn with glDrawElementsInstanced. See GlBackend.
public final class InstancedMesh {
	int layerOrder;
	// Centre of the vertex bounds (mesh space): where a sorted draw measures this mesh's distance from.
	float centreX, centreY, centreZ;
	private final int vao;
	private final int vertexBuffer;
	private final int instanceBuffer;
	private int indexCount;
	static final int BATCH_QUADS = 8192;
	// The uploaded bytes (the pool's key holds them anyway), for TextBatches to move and gather.
	ByteBuffer vertices;
	// How many displays' instances this mesh stands for: 1, or a batch's members.
	int members = 1;
	ByteBuffer batch;

	private ByteBuffer staging;
	private int instanceCount;
	private int instanceCapacity = 64;
	private int uploadedCapacity;
	private boolean active;
	private boolean closed;

	private InstancedMesh(int vao, int vertexBuffer, int instanceBuffer, int indexCount) {
		this.vao = vao;
		this.vertexBuffer = vertexBuffer;
		this.instanceBuffer = instanceBuffer;
		this.indexCount = indexCount;
		this.staging = MemoryUtil.memAlloc(instanceCapacity * DisplayVertexFormat.INSTANCE_STRIDE);
	}

	public static InstancedMesh upload(ByteBuffer vertexData, int quadCount) {
		int indices = GlBackend.quadIndexBuffer(quadCount * 6);
		int previousVao = org.lwjgl.opengl.GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
		int vao = GL30.glGenVertexArrays();
		int vbo = GL15.glGenBuffers();
		int ibo = GL15.glGenBuffers();

		GlApi._glBindVertexArray(vao);
		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GlApi._glBufferData(GL15.GL_ARRAY_BUFFER, vertexData, GL15.GL_STATIC_DRAW);
		GlBackend.setupVertexAttributes();

		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, ibo);
		GlApi._glBufferData(GL15.GL_ARRAY_BUFFER, 64L * DisplayVertexFormat.INSTANCE_STRIDE, GL15.GL_STREAM_DRAW);
		GlBackend.setupInstanceAttributes();

		// The element buffer binding belongs to the vertex array, so it is bound while ours is current.
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indices);

		GlApi._glBindVertexArray(previousVao);
		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		InstancedMesh mesh = new InstancedMesh(vao, vbo, ibo, quadCount * 6);
		mesh.uploadedCapacity = 64 * DisplayVertexFormat.INSTANCE_STRIDE;
		return mesh;
	}

	// An empty batch; {@link #append} fills it.
	static InstancedMesh batch() {
		GlBackend.quadIndexBuffer(BATCH_QUADS * 6);
		return upload(ByteBuffer.allocateDirect(0), 0);
	}

	void reset(int order) {
		layerOrder = order;
		indexCount = 0;
		instanceCount = 0;
		members = 0;
		TextBatches.identity(staging, nextInstance());
	}

	// Makes room for {@code member}'s vertices; @return where they start.
	int reserve(InstancedMesh member) {
		int at = indexCount / 6 * 4 * DisplayVertexFormat.VERTEX_STRIDE;
		batch = TextBatches.grow(batch, at + member.vertices.limit());
		batch.clear();
		indexCount += member.vertices.limit() / DisplayVertexFormat.VERTEX_STRIDE / 4 * 6;
		members++;
		return at;
	}

	// Re-specifies the vertex buffer with this frame's batch; the vertex array keeps pointing at it.
	void vertexData() {
		ByteBuffer bytes = batch.position(0).limit(indexCount / 6 * 4 * DisplayVertexFormat.VERTEX_STRIDE);
		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexBuffer);
		GlApi._glBufferData(GL15.GL_ARRAY_BUFFER, bytes, GL15.GL_STREAM_DRAW);
		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
	}

	public boolean markActive() {
		if (active) return false;
		active = true;
		return true;
	}

	public void beginFrame() {
		if (closed) return;
		active = false;
		instanceCount = 0;
	}

	public int nextInstance() {
		if (instanceCount == instanceCapacity) {
			instanceCapacity *= 2;
			staging = MemoryUtil.memRealloc(staging, instanceCapacity * DisplayVertexFormat.INSTANCE_STRIDE);
			staging.clear();
		}
		// instanceBytes() narrowed the limit for last frame's upload; absolute puts check against it.
		if (instanceCount == 0) staging.clear();
		return instanceCount++ * DisplayVertexFormat.INSTANCE_STRIDE;
	}

	// Native order, written with absolute puts (see the 1.21.6+ branch).
	public ByteBuffer staging() {
		return staging;
	}

	public int instanceCount() {
		return instanceCount;
	}

	public int indexCount() {
		return indexCount;
	}

	public ByteBuffer instanceBytes() {
		return staging.position(0).limit(instanceCount * DisplayVertexFormat.INSTANCE_STRIDE);
	}

	// Uploads this frame's records and draws them. The program and raster state are already set.
	public void draw() {
		if (instanceCount == 0 || closed) return;
		drawRecords(instanceBytes(), 0, instanceCount);
	}

	// Draws {@code count} records starting at {@code offset} in {@code source}, at most as many as this frame has.
	void drawRecords(ByteBuffer source, int offset, int count) {
		if (closed) return;
		int end = offset + count * DisplayVertexFormat.INSTANCE_STRIDE;
		ByteBuffer bytes = source.duplicate().order(source.order()).limit(end).position(offset);
		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceBuffer);
		int needed = instanceCapacity * DisplayVertexFormat.INSTANCE_STRIDE;
		if (needed > uploadedCapacity) {
			GlApi._glBufferData(GL15.GL_ARRAY_BUFFER, (long) needed, GL15.GL_STREAM_DRAW);
			uploadedCapacity = needed;
		}
		GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, bytes);
		GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GlApi._glBindVertexArray(vao);
		GL33.glDrawElementsInstanced(org.lwjgl.opengl.GL11.GL_TRIANGLES, indexCount, org.lwjgl.opengl.GL11.GL_UNSIGNED_INT, 0L, count);
	}

	public void close() {
		if (closed) return;
		closed = true;
		GL30.glDeleteVertexArrays(vao);
		GL15.glDeleteBuffers(vertexBuffer);
		GL15.glDeleteBuffers(instanceBuffer);
		if (batch != null) MemoryUtil.memFree(batch);
		MemoryUtil.memFree(staging);
	}
}
*///?}
