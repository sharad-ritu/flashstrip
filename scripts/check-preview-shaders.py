#!/usr/bin/env python3
"""Compile/link GLSL on the host. Never render frames or start Android/an emulator."""
import ctypes as c
import os
import re
from pathlib import Path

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

project = Path(__file__).resolve().parents[1]
root = project / 'app/src/main/assets/shaders'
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
    surface = create_surface(display, config, (i*5)(0x3057,1,0x3056,1,0x3038))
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
    print(f'Preview shader program: linked; {len(names)} uniforms and {len(attributes)} attributes checked; no frames rendered')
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
