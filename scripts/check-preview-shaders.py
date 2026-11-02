#!/usr/bin/env python3
"""Check GLSL on the host, optionally drawing synthetic fixtures. Never start Android."""
import argparse
import ctypes as c
import math
import os
import re
import struct
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--render-fixtures', action='store_true')
parser.add_argument('--mediump-only', action='store_true', help='Check arithmetic without EGL/GLES')
args = parser.parse_args()

def check_mediump_grid(source):
    """Evaluate the shader's real grid expression with IEEE half-precision operations."""
    def half(value):
        try:
            return struct.unpack('e',struct.pack('e',value))[0]
        except OverflowError:
            return math.copysign(math.inf,value)

    class Vector:
        def __init__(self,*values):
            self.values = tuple(half(v) for v in (values*2 if len(values)==1 else values))

        def __mul__(self,scalar):
            return Vector(*(half(v*scalar) for v in self.values))

        def __truediv__(self,scalar):
            return Vector(*(half(v/scalar) for v in self.values))

    class Scalar(float):
        def __truediv__(self,other):
            return Scalar(half(float(self)/float(other)))

    expression = re.search(r'vec2\s+grid\s*=\s*([^;]+);',source).group(1)
    maximum = lambda a,b: Vector(*(max(x,y) for x,y in zip(a.values,b.values)))
    for width,height in ((640,480),(1080,1920),(1920,1080),(2160,3840)):
        for detail in (180,480,720,1000,1600):
            for strength in (0.25,0.5,1.0):
                longest = half(max(width,height))
                edge = half(longest+(min(longest,detail)-longest)*strength)
                # The expression is checked-in GLSL, restricted to its arithmetic inputs.
                grid = eval(expression,{'__builtins__':{}},dict(
                    max=maximum,vec2=Vector,uSize=Vector(width,height),
                    edge=Scalar(edge),longest=Scalar(longest)))
                assert all(math.isfinite(v) and v>0 for v in grid.values), (
                    f'{width}x{height}, detail {detail}, strength {strength}: '
                    f'mediump grid {grid.values} makes camera UVs invalid')
    print('Limited-precision grid: 60 resolution/detail/strength combinations stay finite')

project = Path(__file__).resolve().parents[1]
root = project / 'app/src/main/assets/shaders'
if args.mediump_only:
    check_mediump_grid((root / 'camera.frag').read_text())
    raise SystemExit(0)

os.environ['EGL_PLATFORM'] = 'surfaceless'
os.environ['LIBGL_ALWAYS_SOFTWARE'] = '1'
egl = c.CDLL('libEGL.so.1')
gl = c.CDLL('libGLESv2.so.2')
p = c.c_void_p
i = c.c_int
u = c.c_uint

def bind(lib, name, result, args):
    fn = getattr(lib, name)
    fn.restype, fn.argtypes = result, args
    return fn

get_display = bind(egl, 'eglGetDisplay', p, [p])
initialize = bind(egl, 'eglInitialize', u, [p, c.POINTER(i), c.POINTER(i)])
choose = bind(egl, 'eglChooseConfig', u, [p,c.POINTER(i),c.POINTER(p),i,c.POINTER(i)])
bind_api = bind(egl, 'eglBindAPI', u, [u])
create_context = bind(egl, 'eglCreateContext', p, [p,p,p,c.POINTER(i)])
create_surface = bind(egl, 'eglCreatePbufferSurface', p, [p,p,c.POINTER(i)])
make_current = bind(egl, 'eglMakeCurrent', u, [p,p,p,p])
destroy_context = bind(egl, 'eglDestroyContext', u, [p,p])
destroy_surface = bind(egl, 'eglDestroySurface', u, [p,p])
terminate = bind(egl, 'eglTerminate', u, [p])
create_shader = bind(gl, 'glCreateShader', u, [u])
shader_source = bind(gl, 'glShaderSource', None, [u,i,c.POINTER(c.c_char_p),c.POINTER(i)])
compile_shader = bind(gl, 'glCompileShader', None, [u])
shader_status = bind(gl, 'glGetShaderiv', None, [u,u,c.POINTER(i)])
shader_log = bind(gl, 'glGetShaderInfoLog', None, [u,i,c.POINTER(i),p])
delete_shader = bind(gl, 'glDeleteShader', None, [u])
create_program = bind(gl, 'glCreateProgram', u, [])
attach_shader = bind(gl, 'glAttachShader', None, [u,u])
link_program = bind(gl, 'glLinkProgram', None, [u])
program_status = bind(gl, 'glGetProgramiv', None, [u,u,c.POINTER(i)])
program_log = bind(gl, 'glGetProgramInfoLog', None, [u,i,c.POINTER(i),p])
delete_program = bind(gl, 'glDeleteProgram', None, [u])
uniform_location = bind(gl, 'glGetUniformLocation', i, [u,c.c_char_p])
attribute_location = bind(gl, 'glGetAttribLocation', i, [u,c.c_char_p])

def check_pixels(program, display, context):
    """Feed an EGLImage through the production external-OES shader and read back colors."""
    f = c.c_float
    gen_textures = bind(gl, 'glGenTextures', None, [i, c.POINTER(u)])
    delete_textures = bind(gl, 'glDeleteTextures', None, [i, c.POINTER(u)])
    bind_texture = bind(gl, 'glBindTexture', None, [u,u])
    tex_parameter = bind(gl, 'glTexParameteri', None, [u,u,i])
    tex_image = bind(gl, 'glTexImage2D', None, [u,i,i,i,i,i,u,u,p])
    use_program = bind(gl, 'glUseProgram', None, [u])
    uniform1i = bind(gl, 'glUniform1i', None, [i,i])
    uniform2f = bind(gl, 'glUniform2f', None, [i,f,f])
    uniform3f = bind(gl, 'glUniform3f', None, [i,f,f,f])
    uniform4f = bind(gl, 'glUniform4f', None, [i,f,f,f,f])
    uniform_matrix3 = bind(gl, 'glUniformMatrix3fv', None, [i,i,u,c.POINTER(f)])
    uniform_matrix4 = bind(gl, 'glUniformMatrix4fv', None, [i,i,u,c.POINTER(f)])
    vertex_pointer = bind(gl, 'glVertexAttribPointer', None, [u,i,u,u,i,p])
    enable_attribute = bind(gl, 'glEnableVertexAttribArray', None, [u])
    viewport = bind(gl, 'glViewport', None, [i,i,i,i])
    draw = bind(gl, 'glDrawArrays', None, [u,i,i])
    read_pixels = bind(gl, 'glReadPixels', None, [i,i,i,i,u,u,p])
    get_error = bind(gl, 'glGetError', u, [])
    finish = bind(gl, 'glFinish', None, [])
    proc = bind(egl, 'eglGetProcAddress', p, [c.c_char_p])
    create_image = c.CFUNCTYPE(p,p,p,u,p,c.POINTER(i))(proc(b'eglCreateImageKHR'))
    destroy_image = c.CFUNCTYPE(u,p,p)(proc(b'eglDestroyImageKHR'))
    image_target = c.CFUNCTYPE(None,u,p)(proc(b'glEGLImageTargetTexture2DOES'))
    textures = (u*2)()
    gen_textures(2,textures)
    image = None
    try:
        fixture = (c.c_ubyte*(64*64*4))()
        colors = ((224,48,32,255),(48,208,64,255),(48,80,224,255),(224,192,48,255))
        for y in range(64):
            for x in range(64):
                fixture[(y*64+x)*4:(y*64+x+1)*4] = colors[(y//32)*2+x//32]
        bind_texture(0x0DE1,textures[0])
        tex_parameter(0x0DE1,0x2801,0x2601)
        tex_parameter(0x0DE1,0x2800,0x2601)
        tex_image(0x0DE1,0,0x1908,64,64,0,0x1908,0x1401,fixture)
        image = create_image(display,context,0x30B1,p(textures[0]),(i*3)(0x30D2,1,0x3038))
        assert image, 'Cannot create host camera-texture fixture'
        bind_texture(0x8D65,textures[1])
        for name, value in ((0x2801,0x2601),(0x2800,0x2601),(0x2802,0x812F),(0x2803,0x812F)):
            tex_parameter(0x8D65,name,value)
        image_target(0x8D65,image)
        use_program(program)
        location = lambda name: uniform_location(program,name.encode())
        uniform1i(location('uCamera'),0)
        uniform_matrix4(location('uTextureMatrix'),1,0,(f*16)(1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1))
        uniform_matrix3(location('uColorMatrix'),1,0,(f*9)(1,0,0,0,1,0,0,0,1))
        uniform3f(location('uColorOffset'),0,0,0)
        uniform4f(location('uLens'),0,0,0,0)
        quad = (f*16)(-1,-1,0,0,1,-1,1,0,-1,1,0,1,1,1,1,1)
        for name, offset in (('aPosition',0),('aUv',8)):
            at = attribute_location(program,name.encode())
            vertex_pointer(at,2,0x1406,0,16,p(c.addressof(quad)+offset))
            enable_attribute(at)
        viewport(0,0,64,64)
        assert get_error() == 0, 'Host fixture setup failed'
        for width,height in ((640,480),(1080,1920),(1920,1080),(2160,3840)):
            uniform2f(location('uSize'),width,height)
            uniform4f(location('uDetail'),1600,256,0,0)
            for bypass in (True,False):
                uniform4f(location('uFilm'),0,0,1,1 if bypass else 0)
                draw(0x0005,0,4)
                finish()
                assert get_error() == 0, 'Host fixture draw failed'
                samples = []
                for x,y in ((16,16),(48,16),(16,48),(48,48)):
                    pixel = (c.c_ubyte*4)()
                    read_pixels(x,y,1,1,0x1908,0x1401,pixel)
                    samples.append(tuple(pixel))
                error = max(abs(actual[channel]-expected[channel])
                            for actual,expected in zip(samples,colors) for channel in range(3))
                label = 'Original' if bypass else 'active style'
                print(f'{width}x{height} {label}: {samples}, max color error {error}')
                assert error <= 8, f'{width}x{height} {label}: camera colors disappeared'
    finally:
        if image:
            destroy_image(display,image)
        delete_textures(2,textures)

display = get_display(None)
context = surface = None
shaders = []
program = 0
try:
    assert initialize(display, c.byref(i()), c.byref(i())), 'Host EGL initialization failed'
    config, count = p(), i()
    attrs = (i*9)(0x3024,8,0x3033,1,0x3040,4,0x3025,0,0x3038)
    assert choose(display, attrs, c.byref(config), 1, c.byref(count)) and count.value
    assert bind_api(0x30A0)
    context = create_context(display, config, None, (i*3)(0x3098,2,0x3038))
    size = 64 if args.render_fixtures else 1
    surface = create_surface(display, config, (i*5)(0x3057,size,0x3056,size,0x3038))
    assert context and surface and make_current(display,surface,surface,context)
    for filename, kind in [('camera.vert',0x8B31), ('camera.frag',0x8B30)]:
        shader = create_shader(kind)
        shaders.append(shader)
        source = c.c_char_p((root / filename).read_bytes())
        shader_source(shader,1,c.byref(source),None)
        compile_shader(shader)
        status = i()
        shader_status(shader,0x8B81,c.byref(status))
        log = c.create_string_buffer(8192)
        shader_log(shader,len(log),None,log)
        assert status.value, f'{filename}: {log.value.decode()}'
        print(f'{filename}: compiled')
    program = create_program()
    for shader in shaders:
        attach_shader(program,shader)
    link_program(program)
    status = i()
    program_status(program,0x8B82,c.byref(status))
    log = c.create_string_buffer(8192)
    program_log(program,len(log),None,log)
    assert status.value, log.value.decode()
    bindings = (project / 'app/src/main/java/io/github/sharadritu/flashstrip/GpuCameraPreview.kt').read_text()
    names = set(re.findall(r'uniform\("([^"]+)"\)', bindings))
    assert names, 'No preview uniform bindings found'
    for name in sorted(names):
        assert uniform_location(program,name.encode()) >= 0, f'Missing uniform: {name}'
    attributes = set(re.findall(r'glGetAttribLocation\(program,\s*"([^"]+)"\)', bindings))
    for name in attributes:
        assert attribute_location(program,name.encode()) >= 0, f'Missing vertex attribute: {name}'
    print(f'Preview shader program: linked; {len(names)} uniforms and {len(attributes)} attributes checked')
    if args.render_fixtures:
        check_pixels(program,display,context)
    else:
        print('No frames rendered')
    check_mediump_grid((root / 'camera.frag').read_text())
finally:
    if program:
        delete_program(program)
    for shader in shaders:
        delete_shader(shader)
    if display:
        make_current(display,None,None,None)
        if surface:
            destroy_surface(display,surface)
        if context:
            destroy_context(display,context)
        terminate(display)
